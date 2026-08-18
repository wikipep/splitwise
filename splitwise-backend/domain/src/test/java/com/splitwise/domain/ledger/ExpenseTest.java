package com.splitwise.domain.ledger;

import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.shared.Money;
import com.splitwise.domain.shared.exception.CurrencyMismatchException;
import com.splitwise.domain.shared.exception.DuplicateParticipantException;
import com.splitwise.domain.shared.exception.ExpenseDeletedException;
import com.splitwise.domain.shared.exception.InvalidAmountException;
import com.splitwise.domain.shared.exception.PayersSumMismatchException;
import com.splitwise.domain.shared.exception.SplitsSumMismatchException;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Invarianti della spesa")
class ExpenseTest {

    private static final ExpenseId EXPENSE_ID = ExpenseId.of(UUID.randomUUID());
    private static final GroupId GROUP_ID = GroupId.of(UUID.randomUUID());
    private static final Instant NOW = Instant.parse("2026-08-18T10:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 8, 18);

    private ExpenseDraft draft(Money total, List<Payer> payers, List<Share> splits) {
        return new ExpenseDraft("Cena", null, total, TODAY, ExpenseCategory.FOOD_AND_DRINK,
                SplitStrategy.EQUAL, payers, splits);
    }

    private ExpenseDraft balancedDraft() {
        return draft(Money.of("90.00", EUR),
                List.of(Payer.of(ALICE, Money.of("90.00", EUR))),
                List.of(Share.of(ALICE, Money.of("30.00", EUR), ShareInput.equal()),
                        Share.of(BOB, Money.of("30.00", EUR), ShareInput.equal()),
                        Share.of(CARLA, Money.of("30.00", EUR), ShareInput.equal())));
    }

    @Test
    void una_spesa_bilanciata_viene_creata_alla_versione_uno() {
        Expense expense = Expense.create(EXPENSE_ID, GROUP_ID, balancedDraft(), ALICE, NOW);

        assertThat(expense.version()).isEqualTo(1L);
        assertThat(expense.revisions()).hasSize(1);
        assertThat(expense.revisions().getFirst().type()).isEqualTo(ExpenseRevision.RevisionType.CREATED);
        assertThat(expense.participants()).containsExactlyInAnyOrder(ALICE, BOB, CARLA);
    }

    @Test
    void effetto_netto_per_utente() {
        Expense expense = Expense.create(EXPENSE_ID, GROUP_ID, balancedDraft(), ALICE, NOW);

        assertThat(expense.netEffectFor(ALICE)).isEqualTo(Money.of("60.00", EUR));
        assertThat(expense.netEffectFor(BOB)).isEqualTo(Money.of("-30.00", EUR));
        assertThat(expense.netEffectFor(CARLA)).isEqualTo(Money.of("-30.00", EUR));
    }

    @Test
    void supporta_piu_pagatori() {
        ExpenseDraft draft = draft(Money.of("120.00", EUR),
                List.of(Payer.of(ALICE, Money.of("100.00", EUR)), Payer.of(BOB, Money.of("20.00", EUR))),
                List.of(Share.of(ALICE, Money.of("60.00", EUR), ShareInput.equal()),
                        Share.of(BOB, Money.of("30.00", EUR), ShareInput.equal()),
                        Share.of(CARLA, Money.of("30.00", EUR), ShareInput.equal())));

        Expense expense = Expense.create(EXPENSE_ID, GROUP_ID, draft, ALICE, NOW);

        assertThat(expense.netEffectFor(ALICE)).isEqualTo(Money.of("40.00", EUR));
        assertThat(expense.netEffectFor(BOB)).isEqualTo(Money.of("-10.00", EUR));
        assertThat(expense.netEffectFor(CARLA)).isEqualTo(Money.of("-30.00", EUR));
    }

    @Test
    void rifiuta_anticipi_che_non_sommano_al_totale() {
        ExpenseDraft draft = draft(Money.of("90.00", EUR),
                List.of(Payer.of(ALICE, Money.of("80.00", EUR))),
                List.of(Share.of(ALICE, Money.of("90.00", EUR), ShareInput.equal())));

        assertThatThrownBy(() -> Expense.create(EXPENSE_ID, GROUP_ID, draft, ALICE, NOW))
                .isInstanceOf(PayersSumMismatchException.class);
    }

    @Test
    void rifiuta_quote_che_non_sommano_al_totale() {
        ExpenseDraft draft = draft(Money.of("90.00", EUR),
                List.of(Payer.of(ALICE, Money.of("90.00", EUR))),
                List.of(Share.of(ALICE, Money.of("45.00", EUR), ShareInput.equal()),
                        Share.of(BOB, Money.of("44.00", EUR), ShareInput.equal())));

        assertThatThrownBy(() -> Expense.create(EXPENSE_ID, GROUP_ID, draft, ALICE, NOW))
                .isInstanceOf(SplitsSumMismatchException.class);
    }

    @Test
    void rifiuta_valute_miste() {
        ExpenseDraft draft = draft(Money.of("90.00", EUR),
                List.of(Payer.of(ALICE, Money.of("90.00", USD))),
                List.of(Share.of(ALICE, Money.of("90.00", EUR), ShareInput.equal())));

        assertThatThrownBy(() -> Expense.create(EXPENSE_ID, GROUP_ID, draft, ALICE, NOW))
                .isInstanceOf(CurrencyMismatchException.class);
    }

    @Test
    void rifiuta_totale_non_positivo() {
        ExpenseDraft draft = draft(Money.of("0.00", EUR),
                List.of(Payer.of(ALICE, Money.of("0.00", EUR))),
                List.of(Share.of(ALICE, Money.of("0.00", EUR), ShareInput.equal())));

        assertThatThrownBy(() -> Expense.create(EXPENSE_ID, GROUP_ID, draft, ALICE, NOW))
                .isInstanceOf(InvalidAmountException.class);
    }

    @Test
    void rifiuta_un_pagatore_ripetuto() {
        ExpenseDraft draft = draft(Money.of("90.00", EUR),
                List.of(Payer.of(ALICE, Money.of("45.00", EUR)), Payer.of(ALICE, Money.of("45.00", EUR))),
                List.of(Share.of(ALICE, Money.of("90.00", EUR), ShareInput.equal())));

        assertThatThrownBy(() -> Expense.create(EXPENSE_ID, GROUP_ID, draft, ALICE, NOW))
                .isInstanceOf(DuplicateParticipantException.class);
    }

    @Test
    void la_modifica_incrementa_la_versione_e_registra_le_differenze() {
        Expense expense = Expense.create(EXPENSE_ID, GROUP_ID, balancedDraft(), ALICE, NOW);

        ExpenseDraft updated = new ExpenseDraft("Cena di compleanno", null, Money.of("120.00", EUR),
                TODAY, ExpenseCategory.FOOD_AND_DRINK, SplitStrategy.EQUAL,
                List.of(Payer.of(ALICE, Money.of("120.00", EUR))),
                List.of(Share.of(ALICE, Money.of("40.00", EUR), ShareInput.equal()),
                        Share.of(BOB, Money.of("40.00", EUR), ShareInput.equal()),
                        Share.of(CARLA, Money.of("40.00", EUR), ShareInput.equal())));

        Expense modified = expense.update(updated, BOB, NOW.plusSeconds(60));

        assertThat(modified.version()).isEqualTo(2L);
        assertThat(modified.revisions()).hasSize(2);
        assertThat(modified.revisions().getLast().changes())
                .extracting(FieldChange::field)
                .contains("description", "total", "payers", "splits");
        // La spesa originale non e' stata toccata: l'aggregato e' immutabile.
        assertThat(expense.version()).isEqualTo(1L);
        assertThat(expense.total()).isEqualTo(Money.of("90.00", EUR));
    }

    @Test
    void eliminazione_logica_e_ripristino() {
        Expense expense = Expense.create(EXPENSE_ID, GROUP_ID, balancedDraft(), ALICE, NOW);

        Expense deleted = expense.softDelete(ALICE, NOW.plusSeconds(10));
        assertThat(deleted.deleted()).isTrue();
        assertThat(deleted.revisions().getLast().type()).isEqualTo(ExpenseRevision.RevisionType.DELETED);

        assertThatThrownBy(() -> deleted.update(balancedDraft(), ALICE, NOW.plusSeconds(20)))
                .isInstanceOf(ExpenseDeletedException.class);

        Expense restored = deleted.restoreDeleted(ALICE, NOW.plusSeconds(30));
        assertThat(restored.deleted()).isFalse();
        assertThat(restored.version()).isEqualTo(3L);
        assertThat(restored.total()).isEqualTo(Money.of("90.00", EUR));
    }
}
