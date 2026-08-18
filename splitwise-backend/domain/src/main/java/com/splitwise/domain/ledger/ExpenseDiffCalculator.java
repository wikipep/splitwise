package com.splitwise.domain.ledger;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Calcola le differenze fra una spesa e la sua nuova versione.
 * <p>
 * Alimenta due cose che gli utenti usano davvero: lo storico modifiche della spesa e il testo
 * dell'activity feed ("Marco ha cambiato l'importo da 100,00 EUR a 120,00 EUR").
 */
public final class ExpenseDiffCalculator {

    private ExpenseDiffCalculator() {
    }

    public static List<FieldChange> diff(Expense before, ExpenseDraft after) {
        List<FieldChange> changes = new ArrayList<>();

        compare(changes, "description", before.description(), after.description());
        compare(changes, "notes", before.notes(), after.notes());
        compare(changes, "total", before.total().toString(), after.total().toString());
        compare(changes, "date", before.date().toString(), after.date().toString());
        compare(changes, "category", before.category().name(), after.category().name());
        compare(changes, "splitStrategy", before.splitStrategy().name(), after.splitStrategy().name());
        compare(changes, "payers", renderPayers(before.payers()), renderPayers(after.payers()));
        compare(changes, "splits", renderShares(before.splits()), renderShares(after.splits()));

        return List.copyOf(changes);
    }

    private static void compare(List<FieldChange> changes, String field, String before, String after) {
        if (!Objects.equals(before, after)) {
            changes.add(new FieldChange(field, before, after));
        }
    }

    private static String renderPayers(List<Payer> payers) {
        return payers.stream()
                .sorted((a, b) -> a.userId().compareTo(b.userId()))
                .map(p -> p.userId() + "=" + p.amount())
                .collect(Collectors.joining(", "));
    }

    private static String renderShares(List<Share> shares) {
        return shares.stream()
                .sorted((a, b) -> a.userId().compareTo(b.userId()))
                .map(s -> s.userId() + "=" + s.owed())
                .collect(Collectors.joining(", "));
    }
}
