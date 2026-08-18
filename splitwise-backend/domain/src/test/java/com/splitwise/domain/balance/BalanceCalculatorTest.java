package com.splitwise.domain.balance;

import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.ledger.Expense;
import com.splitwise.domain.ledger.ExpenseCategory;
import com.splitwise.domain.ledger.ExpenseDraft;
import com.splitwise.domain.ledger.ExpenseId;
import com.splitwise.domain.ledger.LedgerEntry;
import com.splitwise.domain.ledger.Payer;
import com.splitwise.domain.ledger.Settlement;
import com.splitwise.domain.ledger.SettlementId;
import com.splitwise.domain.ledger.SettlementMethod;
import com.splitwise.domain.ledger.Share;
import com.splitwise.domain.ledger.ShareInput;
import com.splitwise.domain.ledger.SplitStrategy;
import com.splitwise.domain.shared.CurrencyCode;
import com.splitwise.domain.shared.Money;
import com.splitwise.domain.user.UserId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static com.splitwise.domain.DomainFixtures.ALICE;
import static com.splitwise.domain.DomainFixtures.BOB;
import static com.splitwise.domain.DomainFixtures.CARLA;
import static com.splitwise.domain.DomainFixtures.EUR;
import static com.splitwise.domain.DomainFixtures.USD;
import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Calcolo dei saldi")
class BalanceCalculatorTest {

    private static final GroupId GROUP = GroupId.of(UUID.randomUUID());
    private static final Instant NOW = Instant.parse("2026-08-18T10:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 8, 18);

    private Expense expense(String total, CurrencyCode currency, UserId payer, List<UserId> participants) {
        Money amount = Money.of(total, currency);
        List<Money> parts = amount.allocateEqually(participants.size());
        List<Share> shares = new java.util.ArrayList<>();
        for (int i = 0; i < participants.size(); i++) {
            shares.add(Share.of(participants.get(i), parts.get(i), ShareInput.equal()));
        }
        ExpenseDraft draft = new ExpenseDraft("Spesa", null, amount, TODAY, ExpenseCategory.GENERAL,
                SplitStrategy.EQUAL, List.of(Payer.of(payer, amount)), shares);
        return Expense.create(ExpenseId.of(UUID.randomUUID()), GROUP, draft, payer, NOW);
    }

    private Money balanceOf(CurrencyBalances balances, CurrencyCode currency, UserId user) {
        return balances.forCurrency(currency).stream()
                .filter(b -> b.userId().equals(user))
                .map(Balance::amount)
                .findFirst()
                .orElse(Money.zero(currency));
    }

    @Test
    void il_saldo_e_la_somma_dei_movimenti() {
        List<LedgerEntry> ledger = List.of(
                // ALICE anticipa 90 divisi in tre:  ALICE +60, BOB -30, CARLA -30
                expense("90.00", EUR, ALICE, List.of(ALICE, BOB, CARLA)),
                // BOB anticipa 30 divisi in tre:    BOB   +20, ALICE -10, CARLA -10
                expense("30.00", EUR, BOB, List.of(ALICE, BOB, CARLA)));

        CurrencyBalances balances = BalanceCalculator.netBalances(ledger);

        assertThat(balanceOf(balances, EUR, ALICE)).isEqualTo(Money.of("50.00", EUR));
        assertThat(balanceOf(balances, EUR, BOB)).isEqualTo(Money.of("-10.00", EUR));
        assertThat(balanceOf(balances, EUR, CARLA)).isEqualTo(Money.of("-40.00", EUR));
    }

    @Test
    void la_somma_dei_saldi_di_una_valuta_e_sempre_zero() {
        List<LedgerEntry> ledger = List.of(
                expense("100.00", EUR, ALICE, List.of(ALICE, BOB, CARLA)),
                expense("55.55", EUR, CARLA, List.of(ALICE, CARLA)),
                expense("7.77", EUR, BOB, List.of(ALICE, BOB, CARLA)));

        CurrencyBalances balances = BalanceCalculator.netBalances(ledger);

        Money sum = Money.sum(balances.forCurrency(EUR).stream().map(Balance::amount).toList(), EUR);
        assertThat(sum).isEqualTo(Money.zero(EUR));
    }

    @Test
    void le_valute_restano_separate() {
        List<LedgerEntry> ledger = List.of(
                expense("90.00", EUR, ALICE, List.of(ALICE, BOB, CARLA)),
                expense("60.00", USD, BOB, List.of(ALICE, BOB)));

        CurrencyBalances balances = BalanceCalculator.netBalances(ledger);

        assertThat(balances.currencies()).containsExactly(EUR, USD);
        assertThat(balanceOf(balances, EUR, ALICE)).isEqualTo(Money.of("60.00", EUR));
        assertThat(balanceOf(balances, USD, ALICE)).isEqualTo(Money.of("-30.00", USD));
        assertThat(balances.forUser(ALICE))
                .containsExactlyInAnyOrder(Money.of("60.00", EUR), Money.of("-30.00", USD));
        assertThat(balances.isSettled(ALICE)).isFalse();
    }

    @Test
    void il_rimborso_riduce_il_debito() {
        Settlement settlement = Settlement.record(SettlementId.of(UUID.randomUUID()), GROUP,
                CARLA, ALICE, Money.of("30.00", EUR), TODAY, SettlementMethod.BANK_TRANSFER, null, CARLA, NOW);

        List<LedgerEntry> ledger = List.of(
                expense("90.00", EUR, ALICE, List.of(ALICE, BOB, CARLA)),
                settlement);

        CurrencyBalances balances = BalanceCalculator.netBalances(ledger);

        assertThat(balanceOf(balances, EUR, CARLA)).isEqualTo(Money.zero(EUR));
        assertThat(balanceOf(balances, EUR, ALICE)).isEqualTo(Money.of("30.00", EUR));
        assertThat(balances.isSettled(CARLA)).isTrue();
    }

    @Test
    void le_spese_eliminate_non_incidono_sui_saldi() {
        Expense deleted = expense("90.00", EUR, ALICE, List.of(ALICE, BOB, CARLA))
                .softDelete(ALICE, NOW.plusSeconds(5));

        CurrencyBalances balances = BalanceCalculator.netBalances(List.of(deleted));

        assertThat(balances.currencies()).isEmpty();
    }

    @Test
    void i_debiti_a_coppie_compensano_le_direzioni_opposte() {
        List<LedgerEntry> ledger = List.of(
                expense("30.00", EUR, ALICE, List.of(ALICE, BOB)),   // BOB deve 15 ad ALICE
                expense("10.00", EUR, BOB, List.of(ALICE, BOB)));    // ALICE deve 5 a BOB

        List<DebtEdge> edges = BalanceCalculator.pairwise(ledger).get(EUR);

        assertThat(edges).containsExactly(DebtEdge.of(BOB, ALICE, Money.of("10.00", EUR)));
    }
}
