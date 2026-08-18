package com.splitwise.persistence;

import com.splitwise.application.port.out.persistence.ExpenseRepository;
import com.splitwise.application.port.out.persistence.GroupRepository;
import com.splitwise.application.port.out.persistence.LedgerQueryPort;
import com.splitwise.application.port.out.persistence.UserRepository;
import com.splitwise.application.port.out.system.IdGenerator;
import com.splitwise.domain.balance.BalanceCalculator;
import com.splitwise.domain.balance.CurrencyBalances;
import com.splitwise.domain.group.Group;
import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.group.GroupRole;
import com.splitwise.domain.group.GroupType;
import com.splitwise.domain.ledger.Expense;
import com.splitwise.domain.ledger.ExpenseCategory;
import com.splitwise.domain.ledger.ExpenseDraft;
import com.splitwise.domain.ledger.ExpenseId;
import com.splitwise.domain.ledger.Payer;
import com.splitwise.domain.ledger.Share;
import com.splitwise.domain.ledger.ShareInput;
import com.splitwise.domain.ledger.SplitStrategy;
import com.splitwise.domain.shared.CurrencyCode;
import com.splitwise.domain.shared.Money;
import com.splitwise.domain.user.Email;
import com.splitwise.domain.user.User;
import com.splitwise.domain.user.UserId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifica su PostgreSQL reale.
 * <p>
 * Copre cio' che il test end-to-end su H2 non puo' coprire: che le migrazioni Flyway girino, che
 * lo schema prodotto combaci con la mappatura JPA ({@code ddl-auto: validate}) e che un aggregato
 * salvato e riletto torni identico, arrotondamenti compresi.
 * <p>
 * Viene saltato quando non c'e' un daemon Docker: in CI c'e', su una macchina di sviluppo puo'
 * non esserci, e non e' un buon motivo per rompere la build.
 */
@SpringBootTest
@Testcontainers
@EnabledIf("dockerAvailable")
@DisplayName("Persistenza su PostgreSQL")
class PostgresMigrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("splitwise")
            .withUsername("splitwise")
            .withPassword("splitwise");

    static boolean dockerAvailable() {
        try {
            return DockerClientFactory.instance().isDockerAvailable();
        } catch (RuntimeException e) {
            return false;
        }
    }

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.flyway.enabled", () -> true);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add("splitwise.jwt.secret", () -> "segreto-di-test-lungo-almeno-trentadue-byte");
    }

    @Autowired
    private UserRepository users;

    @Autowired
    private GroupRepository groups;

    @Autowired
    private ExpenseRepository expenses;

    @Autowired
    private LedgerQueryPort ledger;

    @Autowired
    private IdGenerator ids;

    private static final CurrencyCode EUR = CurrencyCode.of("EUR");

    @Test
    void una_spesa_salvata_e_riletta_e_identica_e_i_saldi_tornano() {
        Instant now = Instant.now();

        User alice = users.save(User.register(UserId.of(ids.newId()), "Alice",
                Email.of("alice-" + ids.newId() + "@example.com"), EUR, "hash", now));
        User bob = users.save(User.ghost(UserId.of(ids.newId()), "Bob",
                Email.of("bob-" + ids.newId() + "@example.com"), EUR, now));

        Group group = groups.save(Group
                .create(GroupId.of(ids.newId()), "Casa", GroupType.HOME, EUR, true, alice.id(), now)
                .addMember(bob.id(), GroupRole.MEMBER, now));

        // 100,00 diviso in tre: il centesimo indivisibile deve sopravvivere al round-trip.
        Money total = Money.of("100.00", EUR);
        List<Money> parts = total.allocateEqually(2);
        ExpenseDraft draft = new ExpenseDraft("Bolletta", "trimestrale", total,
                LocalDate.now(), ExpenseCategory.UTILITIES, SplitStrategy.EQUAL,
                List.of(Payer.of(alice.id(), total)),
                List.of(Share.of(alice.id(), parts.get(0), ShareInput.equal()),
                        Share.of(bob.id(), parts.get(1), ShareInput.equal())));

        Expense saved = expenses.save(
                Expense.create(ExpenseId.of(ids.newId()), group.id(), draft, alice.id(), now));

        Optional<Expense> reloaded = expenses.findById(saved.id());

        assertThat(reloaded).isPresent();
        assertThat(reloaded.get().total()).isEqualTo(total);
        assertThat(reloaded.get().payers()).hasSize(1);
        assertThat(reloaded.get().splits()).hasSize(2);
        assertThat(reloaded.get().revisions()).hasSize(1);
        assertThat(reloaded.get().version()).isEqualTo(1L);

        CurrencyBalances balances =
                BalanceCalculator.netBalances(ledger.entriesForGroup(group.id()));
        assertThat(balances.forUser(alice.id())).containsExactly(Money.of("50.00", EUR));
        assertThat(balances.forUser(bob.id())).containsExactly(Money.of("-50.00", EUR));
    }

    @Test
    void la_modifica_aggiunge_una_revisione_senza_duplicare_le_quote() {
        Instant now = Instant.now();

        User alice = users.save(User.register(UserId.of(ids.newId()), "Alice",
                Email.of("alice2-" + ids.newId() + "@example.com"), EUR, "hash", now));
        Group group = groups.save(Group.create(GroupId.of(ids.newId()), "Solo", GroupType.OTHER,
                EUR, true, alice.id(), now));

        ExpenseDraft draft = new ExpenseDraft("Caffe", null, Money.of("2.00", EUR), LocalDate.now(),
                ExpenseCategory.FOOD_AND_DRINK, SplitStrategy.EQUAL,
                List.of(Payer.of(alice.id(), Money.of("2.00", EUR))),
                List.of(Share.of(alice.id(), Money.of("2.00", EUR), ShareInput.equal())));

        Expense saved = expenses.save(
                Expense.create(ExpenseId.of(ids.newId()), group.id(), draft, alice.id(), now));

        ExpenseDraft updated = new ExpenseDraft("Caffe e cornetto", null, Money.of("4.50", EUR),
                LocalDate.now(), ExpenseCategory.FOOD_AND_DRINK, SplitStrategy.EQUAL,
                List.of(Payer.of(alice.id(), Money.of("4.50", EUR))),
                List.of(Share.of(alice.id(), Money.of("4.50", EUR), ShareInput.equal())));

        expenses.save(saved.update(updated, alice.id(), now.plusSeconds(60)));

        Expense reloaded = expenses.findById(saved.id()).orElseThrow();
        assertThat(reloaded.version()).isEqualTo(2L);
        assertThat(reloaded.total()).isEqualTo(Money.of("4.50", EUR));
        assertThat(reloaded.splits()).hasSize(1);
        assertThat(reloaded.revisions()).hasSize(2);
        assertThat(reloaded.revisions().getLast().changes())
                .extracting(change -> change.field())
                .contains("description", "total");
    }
}
