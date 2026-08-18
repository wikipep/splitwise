package com.splitwise.application.dto;

import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.shared.Money;

import java.util.List;

/**
 * Schermata iniziale dell'app: quanto ti devono, quanto devi, e il dettaglio per gruppo e per
 * amico. Tutti gli importi restano separati per valuta.
 */
public record DashboardView(List<Money> youAreOwed,
                            List<Money> youOwe,
                            List<GroupSummary> groups,
                            List<FriendSummary> friends) {

    public record GroupSummary(GroupId groupId, String name, List<Money> yourBalance) {
    }

    public record FriendSummary(UserRef user, List<Money> balance) {
    }
}
