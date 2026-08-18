package com.splitwise.application;

import com.splitwise.application.dto.DashboardView;
import com.splitwise.application.dto.ExpenseView;
import com.splitwise.application.dto.GroupBalancesView;
import com.splitwise.application.dto.GroupView;
import com.splitwise.application.dto.RecordSettlementResult;
import com.splitwise.application.dto.SimplifiedDebtsView;
import com.splitwise.application.port.in.auth.RegisterUserUseCase;
import com.splitwise.application.port.in.group.CreateGroupUseCase;
import com.splitwise.application.port.in.expense.CreateExpenseUseCase;
import com.splitwise.application.port.in.settlement.RecordSettlementUseCase;
import com.splitwise.application.service.auth.AuthService;
import com.splitwise.application.service.balance.BalanceService;
import com.splitwise.application.service.expense.CreateExpenseService;
import com.splitwise.application.service.group.GroupService;
import com.splitwise.application.service.settlement.SettlementService;
import com.splitwise.application.service.support.GroupAccess;
import com.splitwise.application.service.support.ViewMapper;
import com.splitwise.application.service.user.UserService;
import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.group.GroupType;
import com.splitwise.domain.ledger.ExpenseCategory;
import com.splitwise.domain.ledger.Payer;
import com.splitwise.domain.ledger.SettlementMethod;
import com.splitwise.domain.ledger.SplitStrategy;
import com.splitwise.domain.shared.CurrencyCode;
import com.splitwise.domain.shared.Money;
import com.splitwise.domain.split.ParticipantInput;
import com.splitwise.domain.split.SplitRequest;
import com.splitwise.domain.user.UserId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Percorso completo del caso d'uso fondamentale, senza database ne' HTTP:
 * registrazione, creazione gruppo con invitati non ancora registrati, spesa con due pagatori
 * divisa per quote, saldi, transazioni suggerite, rimborso.
 */
@DisplayName("Flusso spesa e saldi")
class ExpenseFlowTest {

    private static final CurrencyCode EUR = CurrencyCode.of("EUR");
    private static final Instant START = Instant.parse("2026-08-18T09:00:00Z");

    private TestAdapters.RecordingNotifications notifications;
    private TestAdapters.RecordingActivityFeed activityFeed;
    private TestAdapters.RecordingEvents events;

    private AuthService authService;
    private GroupService groupService;
    private CreateExpenseService createExpense;
    private SettlementService settlementService;
    private BalanceService balanceService;
    private UserService userService;

    private UserId marco;
    private UserId giulia;
    private UserId luca;
    private GroupId groupId;

    @BeforeEach
    void setUp() {
        TestAdapters.InMemoryUsers users = new TestAdapters.InMemoryUsers();
        TestAdapters.InMemoryGroups groups = new TestAdapters.InMemoryGroups();
        TestAdapters.InMemoryExpenses expenses = new TestAdapters.InMemoryExpenses();
        TestAdapters.InMemorySettlements settlements = new TestAdapters.InMemorySettlements();
        TestAdapters.InMemoryLedger ledger = new TestAdapters.InMemoryLedger(expenses, settlements);
        TestAdapters.DirectTransactionRunner transaction = new TestAdapters.DirectTransactionRunner();
        TestAdapters.FixedClock clock = new TestAdapters.FixedClock(START);
        TestAdapters.SequentialIds ids = new TestAdapters.SequentialIds();

        notifications = new TestAdapters.RecordingNotifications();
        activityFeed = new TestAdapters.RecordingActivityFeed();
        events = new TestAdapters.RecordingEvents();

        ViewMapper viewMapper = new ViewMapper(users);
        GroupAccess groupAccess = new GroupAccess(groups);

        authService = new AuthService(users, new TestAdapters.PlainTextHasher(),
                new StubTokenIssuer(), transaction, ids, clock);
        groupService = new GroupService(groups, users, ledger, groupAccess, activityFeed, events,
                transaction, viewMapper, ids, clock);
        balanceService = new BalanceService(groupAccess, ledger, viewMapper, clock);
        createExpense = new CreateExpenseService(groupAccess, expenses, new com.splitwise.domain.split.SplitCalculator(),
                activityFeed, events, notifications, transaction, viewMapper, ids, clock);
        settlementService = new SettlementService(groupAccess, settlements, balanceService, activityFeed,
                events, notifications, transaction, viewMapper, ids, clock);
        userService = new UserService(users, groups, ledger, viewMapper, transaction);

        marco = UserId.of(authService.register(new RegisterUserUseCase.Command(
                "Marco", "marco@example.com", "password-molto-lunga", EUR)).user().id().value());

        GroupView group = groupService.create(new CreateGroupUseCase.Command(marco,
                "Viaggio Lisbona", GroupType.TRIP, EUR, true,
                List.of(new CreateGroupUseCase.MemberInvite("Giulia", "giulia@example.com"),
                        new CreateGroupUseCase.MemberInvite("Luca", "luca@example.com"))));

        groupId = group.id();
        giulia = memberId(group, "Giulia");
        luca = memberId(group, "Luca");
    }

    private UserId memberId(GroupView group, String name) {
        return group.members().stream()
                .filter(m -> m.user().name().equals(name))
                .map(m -> m.user().id())
                .findFirst()
                .orElseThrow();
    }

    private ExpenseView cenaDaCentoVenti() {
        return createExpense.create(new CreateExpenseUseCase.Command(
                marco, groupId, "Cena Osteria del Porto", "Compleanno di Giulia",
                Money.of("120.00", EUR), LocalDate.of(2026, 8, 17), ExpenseCategory.FOOD_AND_DRINK,
                List.of(Payer.of(marco, Money.of("100.00", EUR)), Payer.of(giulia, Money.of("20.00", EUR))),
                new SplitRequest(SplitStrategy.SHARES, List.of(
                        ParticipantInput.of(marco, "2"),
                        ParticipantInput.of(giulia, "1"),
                        ParticipantInput.of(luca, "1")))));
    }

    private Money balance(GroupBalancesView balances, UserId user) {
        return balances.currencies().stream()
                .flatMap(c -> c.net().stream())
                .filter(b -> b.user().id().equals(user))
                .map(GroupBalancesView.BalanceView::amount)
                .findFirst()
                .orElseThrow();
    }

    @Test
    void gli_invitati_senza_account_diventano_utenti_fantasma() {
        GroupView group = groupService.get(marco, groupId);

        assertThat(group.members()).hasSize(3);
        assertThat(group.members()).filteredOn(m -> m.user().ghost()).hasSize(2);
    }

    @Test
    void la_spesa_viene_divisa_per_quote_e_restituisce_l_effetto_netto() {
        ExpenseView expense = cenaDaCentoVenti();

        assertThat(expense.version()).isEqualTo(1L);
        assertThat(expense.splits())
                .extracting(s -> s.user().id(), ExpenseView.ShareView::owed)
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple(marco, Money.of("60.00", EUR)),
                        org.assertj.core.groups.Tuple.tuple(giulia, Money.of("30.00", EUR)),
                        org.assertj.core.groups.Tuple.tuple(luca, Money.of("30.00", EUR)));
        assertThat(expense.netEffect())
                .extracting(n -> n.user().id(), ExpenseView.AmountView::amount)
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple(marco, Money.of("40.00", EUR)),
                        org.assertj.core.groups.Tuple.tuple(giulia, Money.of("-10.00", EUR)),
                        org.assertj.core.groups.Tuple.tuple(luca, Money.of("-30.00", EUR)));
    }

    @Test
    void la_creazione_notifica_gli_altri_partecipanti_e_alimenta_il_feed() {
        cenaDaCentoVenti();

        assertThat(notifications.sent).hasSize(1);
        assertThat(notifications.sent.getFirst().recipients()).containsExactlyInAnyOrder(giulia, luca);
        assertThat(notifications.sent.getFirst().recipients()).doesNotContain(marco);
        assertThat(activityFeed.entries).extracting(e -> e.type())
                .contains("group.created", "expense.created");
        assertThat(events.published).extracting(e -> e.type()).contains("expense.created");
    }

    @Test
    void i_saldi_riflettono_la_spesa() {
        cenaDaCentoVenti();

        GroupBalancesView balances = balanceService.balances(marco, groupId);

        assertThat(balances.currencies()).hasSize(1);
        assertThat(balance(balances, marco)).isEqualTo(Money.of("40.00", EUR));
        assertThat(balance(balances, giulia)).isEqualTo(Money.of("-10.00", EUR));
        assertThat(balance(balances, luca)).isEqualTo(Money.of("-30.00", EUR));
        assertThat(balances.viewerSummary()).containsExactly(Money.of("40.00", EUR));
    }

    @Test
    void le_transazioni_suggerite_chiudono_i_conti() {
        cenaDaCentoVenti();

        SimplifiedDebtsView suggested = balanceService.suggestedSettlements(marco, groupId);

        assertThat(suggested.byCurrency()).hasSize(1);
        assertThat(suggested.byCurrency().getFirst().transactions())
                .extracting(t -> t.from().id(), t -> t.to().id(), t -> t.amount())
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple(giulia, marco, Money.of("10.00", EUR)),
                        org.assertj.core.groups.Tuple.tuple(luca, marco, Money.of("30.00", EUR)));
    }

    @Test
    void il_rimborso_azzera_la_posizione_e_restituisce_i_saldi_aggiornati() {
        cenaDaCentoVenti();

        RecordSettlementResult result = settlementService.record(new RecordSettlementUseCase.Command(
                luca, groupId, luca, marco, Money.of("30.00", EUR), LocalDate.of(2026, 8, 18),
                SettlementMethod.BANK_TRANSFER, null));

        assertThat(result.warnings()).isEmpty();
        assertThat(balance(result.balancesAfter(), luca)).isEqualTo(Money.zero(EUR));
        assertThat(balance(result.balancesAfter(), marco)).isEqualTo(Money.of("10.00", EUR));
    }

    @Test
    void il_pagamento_in_eccesso_e_ammesso_ma_segnalato() {
        cenaDaCentoVenti();

        RecordSettlementResult result = settlementService.record(new RecordSettlementUseCase.Command(
                giulia, groupId, giulia, marco, Money.of("50.00", EUR), LocalDate.of(2026, 8, 18),
                SettlementMethod.CASH, null));

        assertThat(result.warnings()).singleElement()
                .satisfies(w -> assertThat(w.code()).isEqualTo("settlement-exceeds-balance"));
        // Il credito si e' invertito: ora e' Marco a dover restituire qualcosa a Giulia.
        assertThat(balance(result.balancesAfter(), giulia)).isEqualTo(Money.of("40.00", EUR));
    }

    @Test
    void la_dashboard_aggrega_la_posizione_dell_utente() {
        cenaDaCentoVenti();

        DashboardView dashboard = userService.dashboard(luca);

        assertThat(dashboard.youOwe()).containsExactly(Money.of("30.00", EUR));
        assertThat(dashboard.youAreOwed()).isEmpty();
        assertThat(dashboard.groups()).singleElement()
                .satisfies(g -> assertThat(g.yourBalance()).containsExactly(Money.of("-30.00", EUR)));
        assertThat(dashboard.friends()).singleElement()
                .satisfies(f -> {
                    assertThat(f.user().id()).isEqualTo(marco);
                    assertThat(f.balance()).containsExactly(Money.of("-30.00", EUR));
                });
    }

    /** Emissione token fuori scopo per questo test: interessa solo l'identita' restituita. */
    private static final class StubTokenIssuer
            implements com.splitwise.application.port.out.security.TokenIssuer {
        @Override
        public Tokens issue(com.splitwise.domain.user.User user) {
            return new Tokens("access-" + user.id(), "refresh-" + user.id(), 900L);
        }

        @Override
        public UserId verifyRefreshToken(String refreshToken) {
            return UserId.of(refreshToken.substring("refresh-".length()));
        }
    }
}
