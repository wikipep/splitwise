package com.splitwise.domain.ledger;

import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.shared.CurrencyCode;
import com.splitwise.domain.shared.Money;
import com.splitwise.domain.shared.exception.CurrencyMismatchException;
import com.splitwise.domain.shared.exception.DuplicateParticipantException;
import com.splitwise.domain.shared.exception.ExpenseDeletedException;
import com.splitwise.domain.shared.exception.InvalidAmountException;
import com.splitwise.domain.shared.exception.InvalidSplitInputException;
import com.splitwise.domain.shared.exception.PayersSumMismatchException;
import com.splitwise.domain.shared.exception.SplitsSumMismatchException;
import com.splitwise.domain.user.UserId;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Aggregate root della spesa: il movimento fondamentale del libro mastro.
 * <p>
 * Immutabile e auto-validante. Le invarianti stanno nel costruttore, non nei servizi applicativi:
 * non deve esistere alcun percorso di codice - REST, import massivo, migrazione - capace di
 * costruire una spesa sbilanciata.
 */
public final class Expense implements LedgerEntry {

    private final ExpenseId id;
    private final GroupId groupId;
    private final String description;
    private final String notes;
    private final Money total;
    private final LocalDate date;
    private final ExpenseCategory category;
    private final SplitStrategy splitStrategy;
    private final List<Payer> payers;
    private final List<Share> splits;
    private final UserId createdBy;
    private final Instant createdAt;
    private final Instant updatedAt;
    private final long version;
    private final boolean deleted;
    private final Instant deletedAt;
    private final UserId deletedBy;
    private final List<ExpenseRevision> revisions;

    private Expense(ExpenseId id, GroupId groupId, ExpenseDraft draft, UserId createdBy,
                    Instant createdAt, Instant updatedAt, long version, boolean deleted,
                    Instant deletedAt, UserId deletedBy, List<ExpenseRevision> revisions) {
        this.id = Objects.requireNonNull(id, "id");
        this.groupId = groupId;
        this.description = requireDescription(draft.description());
        this.notes = draft.notes();
        this.total = draft.total();
        this.date = draft.date();
        this.category = draft.category();
        this.splitStrategy = draft.splitStrategy();
        this.payers = draft.payers();
        this.splits = draft.splits();
        this.createdBy = Objects.requireNonNull(createdBy, "createdBy");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt");
        this.version = version;
        this.deleted = deleted;
        this.deletedAt = deletedAt;
        this.deletedBy = deletedBy;
        this.revisions = List.copyOf(revisions);
        validate();
    }

    public static Expense create(ExpenseId id, GroupId groupId, ExpenseDraft draft,
                                 UserId createdBy, Instant now) {
        ExpenseRevision creation = new ExpenseRevision(1, ExpenseRevision.RevisionType.CREATED,
                createdBy, now, List.of());
        return new Expense(id, groupId, draft, createdBy, now, now, 1L, false, null, null,
                List.of(creation));
    }

    /** Ricostruzione dallo storage: non genera revisioni ne' modifica la versione. */
    public static Expense restore(ExpenseId id, GroupId groupId, ExpenseDraft draft, UserId createdBy,
                                  Instant createdAt, Instant updatedAt, long version, boolean deleted,
                                  Instant deletedAt, UserId deletedBy, List<ExpenseRevision> revisions) {
        return new Expense(id, groupId, draft, createdBy, createdAt, updatedAt, version, deleted,
                deletedAt, deletedBy, revisions);
    }

    private void validate() {
        CurrencyCode currency = total.currency();

        if (!total.isPositive()) {
            throw new InvalidAmountException("Il totale della spesa deve essere positivo: " + total);
        }
        if (payers.isEmpty()) {
            throw new PayersSumMismatchException("La spesa deve avere almeno un pagatore");
        }
        if (splits.isEmpty()) {
            throw new SplitsSumMismatchException("La spesa deve avere almeno un beneficiario");
        }
        requireDistinct(payers.stream().map(Payer::userId).toList(), "pagatori");
        requireDistinct(splits.stream().map(Share::userId).toList(), "beneficiari");

        for (Payer payer : payers) {
            requireCurrency(payer.amount(), currency, "importo pagato da " + payer.userId());
        }
        for (Share share : splits) {
            requireCurrency(share.owed(), currency, "quota di " + share.userId());
        }

        Money paid = Money.sum(payers.stream().map(Payer::amount).toList(), currency);
        if (!paid.equals(total)) {
            throw new PayersSumMismatchException(
                    "Totale %s, somma degli anticipi %s".formatted(total, paid));
        }

        Money owed = Money.sum(splits.stream().map(Share::owed).toList(), currency);
        if (!owed.equals(total)) {
            throw new SplitsSumMismatchException(
                    "Totale %s, somma delle quote %s".formatted(total, owed));
        }

        if (splits.stream().anyMatch(s -> s.owed().isNegative())) {
            throw new InvalidSplitInputException("Nessuna quota puo' essere negativa");
        }
    }

    /**
     * Applica una modifica producendo una nuova versione e la relativa voce di storico.
     * Il controllo di concorrenza ottimistico e' a monte: l'application layer confronta la
     * versione attesa dal client prima di chiamare questo metodo.
     */
    public Expense update(ExpenseDraft draft, UserId actor, Instant now) {
        requireNotDeleted();
        List<FieldChange> changes = ExpenseDiffCalculator.diff(this, draft);
        List<ExpenseRevision> updatedRevisions = new ArrayList<>(revisions);
        updatedRevisions.add(new ExpenseRevision(revisions.size() + 1,
                ExpenseRevision.RevisionType.UPDATED, actor, now, changes));
        return new Expense(id, groupId, draft, createdBy, createdAt, now, version + 1, false,
                null, null, updatedRevisions);
    }

    public Expense softDelete(UserId actor, Instant now) {
        requireNotDeleted();
        List<ExpenseRevision> updatedRevisions = new ArrayList<>(revisions);
        updatedRevisions.add(new ExpenseRevision(revisions.size() + 1,
                ExpenseRevision.RevisionType.DELETED, actor, now, List.of()));
        return new Expense(id, groupId, currentDraft(), createdBy, createdAt, now, version + 1,
                true, now, actor, updatedRevisions);
    }

    public Expense restoreDeleted(UserId actor, Instant now) {
        if (!deleted) {
            return this;
        }
        List<ExpenseRevision> updatedRevisions = new ArrayList<>(revisions);
        updatedRevisions.add(new ExpenseRevision(revisions.size() + 1,
                ExpenseRevision.RevisionType.RESTORED, actor, now, List.of()));
        return new Expense(id, groupId, currentDraft(), createdBy, createdAt, now, version + 1,
                false, null, null, updatedRevisions);
    }

    public ExpenseDraft currentDraft() {
        return new ExpenseDraft(description, notes, total, date, category, splitStrategy, payers, splits);
    }

    /** Utenti coinvolti a qualunque titolo: pagatori e beneficiari. */
    public Set<UserId> participants() {
        Set<UserId> participants = new LinkedHashSet<>();
        payers.forEach(p -> participants.add(p.userId()));
        splits.forEach(s -> participants.add(s.userId()));
        return participants;
    }

    public Money netEffectFor(UserId userId) {
        return netEffects().getOrDefault(userId, Money.zero(total.currency()));
    }

    @Override
    public CurrencyCode currency() {
        return total.currency();
    }

    @Override
    public boolean deleted() {
        return deleted;
    }

    @Override
    public Map<UserId, Money> contributions() {
        Map<UserId, Money> result = new LinkedHashMap<>();
        payers.forEach(p -> result.put(p.userId(), p.amount()));
        return result;
    }

    @Override
    public Map<UserId, Money> allocations() {
        Map<UserId, Money> result = new LinkedHashMap<>();
        splits.forEach(s -> result.put(s.userId(), s.owed()));
        return result;
    }

    private void requireNotDeleted() {
        if (deleted) {
            throw new ExpenseDeletedException("La spesa %s e' eliminata: ripristinarla prima di modificarla".formatted(id));
        }
    }

    private static void requireCurrency(Money money, CurrencyCode expected, String what) {
        if (!money.currency().equals(expected)) {
            throw new CurrencyMismatchException(
                    "Valuta incoerente per %s: attesa %s, trovata %s".formatted(what, expected, money.currency()));
        }
    }

    private static void requireDistinct(List<UserId> ids, String what) {
        if (ids.stream().collect(Collectors.toSet()).size() != ids.size()) {
            throw new DuplicateParticipantException("Utente ripetuto fra i " + what);
        }
    }

    private static String requireDescription(String description) {
        if (description == null || description.isBlank()) {
            throw new InvalidSplitInputException("La descrizione della spesa non puo' essere vuota");
        }
        return description.trim();
    }

    public ExpenseId id() {
        return id;
    }

    public Optional<GroupId> groupId() {
        return Optional.ofNullable(groupId);
    }

    public String description() {
        return description;
    }

    public String notes() {
        return notes;
    }

    public Money total() {
        return total;
    }

    public LocalDate date() {
        return date;
    }

    public ExpenseCategory category() {
        return category;
    }

    public SplitStrategy splitStrategy() {
        return splitStrategy;
    }

    public List<Payer> payers() {
        return payers;
    }

    public List<Share> splits() {
        return splits;
    }

    public UserId createdBy() {
        return createdBy;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Instant updatedAt() {
        return updatedAt;
    }

    public long version() {
        return version;
    }

    public Instant deletedAt() {
        return deletedAt;
    }

    public UserId deletedBy() {
        return deletedBy;
    }

    public List<ExpenseRevision> revisions() {
        return revisions;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Expense other && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }
}
