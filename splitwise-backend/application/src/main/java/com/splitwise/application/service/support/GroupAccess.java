package com.splitwise.application.service.support;

import com.splitwise.application.common.AccessDeniedException;
import com.splitwise.application.common.NotFoundException;
import com.splitwise.application.port.out.persistence.GroupRepository;
import com.splitwise.domain.group.Group;
import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.user.UserId;

/**
 * Controllo di accesso ai gruppi, in un solo posto.
 * <p>
 * Distinguere 404 da 403 e' una scelta consapevole: rispondere "gruppo non trovato" a chi non ne
 * fa parte eviterebbe di rivelare l'esistenza del gruppo, ma renderebbe indistinguibile un errore
 * di battitura da un problema di permessi. Qui i gruppi non sono segreti, quindi si risponde 403.
 */
public class GroupAccess {

    private final GroupRepository groups;

    public GroupAccess(GroupRepository groups) {
        this.groups = groups;
    }

    public Group requireMembership(GroupId groupId, UserId actor) {
        Group group = groups.findById(groupId).orElseThrow(() -> NotFoundException.group(groupId));
        if (!group.isMember(actor)) {
            throw new AccessDeniedException(
                    "L'utente %s non e' membro del gruppo %s".formatted(actor, groupId));
        }
        return group;
    }

    public Group require(GroupId groupId) {
        return groups.findById(groupId).orElseThrow(() -> NotFoundException.group(groupId));
    }
}
