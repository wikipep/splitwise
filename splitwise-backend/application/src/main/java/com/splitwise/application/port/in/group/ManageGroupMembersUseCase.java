package com.splitwise.application.port.in.group;

import com.splitwise.application.dto.GroupView;
import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.shared.CurrencyCode;
import com.splitwise.domain.user.UserId;

public interface ManageGroupMembersUseCase {

    GroupView addMember(AddMemberCommand command);

    /** Consentito solo a saldo zero in ogni valuta: l'invariante e' verificata dall'aggregato. */
    GroupView removeMember(UserId actor, GroupId groupId, UserId member);

    GroupView updateSettings(UpdateSettingsCommand command);

    record AddMemberCommand(UserId actor, GroupId groupId, String name, String email) {
    }

    record UpdateSettingsCommand(UserId actor, GroupId groupId, String name,
                                 CurrencyCode defaultCurrency, Boolean simplifyDebts) {
    }
}
