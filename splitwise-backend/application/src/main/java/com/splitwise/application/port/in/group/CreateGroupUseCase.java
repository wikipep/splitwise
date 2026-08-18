package com.splitwise.application.port.in.group;

import com.splitwise.application.dto.GroupView;
import com.splitwise.domain.group.GroupType;
import com.splitwise.domain.shared.CurrencyCode;
import com.splitwise.domain.user.UserId;

import java.util.List;

public interface CreateGroupUseCase {

    GroupView create(Command command);

    /**
     * @param invites partecipanti indicati per email: chi non ha ancora un account viene creato
     *                come utente fantasma, cosi' il gruppo e' utilizzabile da subito
     */
    record Command(UserId actor,
                   String name,
                   GroupType type,
                   CurrencyCode defaultCurrency,
                   boolean simplifyDebts,
                   List<MemberInvite> invites) {

        public Command {
            invites = invites == null ? List.of() : List.copyOf(invites);
        }
    }

    record MemberInvite(String name, String email) {
    }
}
