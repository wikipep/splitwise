package com.splitwise.adapter.rest;

import com.splitwise.adapter.rest.dto.GroupDtos;
import com.splitwise.adapter.rest.mapper.RestMapper;
import com.splitwise.application.port.in.group.CreateGroupUseCase;
import com.splitwise.application.port.in.group.GetGroupUseCase;
import com.splitwise.application.port.in.group.ManageGroupMembersUseCase;
import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.group.GroupType;
import com.splitwise.domain.shared.CurrencyCode;
import com.splitwise.domain.user.UserId;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/groups")
public class GroupController {

    private final CreateGroupUseCase createGroup;
    private final GetGroupUseCase getGroup;
    private final ManageGroupMembersUseCase manageMembers;

    public GroupController(CreateGroupUseCase createGroup, GetGroupUseCase getGroup,
                           ManageGroupMembersUseCase manageMembers) {
        this.createGroup = createGroup;
        this.getGroup = getGroup;
        this.manageMembers = manageMembers;
    }

    @PostMapping
    public ResponseEntity<GroupDtos.Response> create(@AuthenticationPrincipal UserId actor,
                                                     @Valid @RequestBody GroupDtos.CreateRequest request) {
        GroupDtos.Response created = RestMapper.toResponse(createGroup.create(
                new CreateGroupUseCase.Command(actor, request.name(),
                        request.type() == null ? GroupType.OTHER : request.type(),
                        CurrencyCode.of(request.defaultCurrency()),
                        request.simplifyDebts() == null || request.simplifyDebts(),
                        request.invites() == null ? List.of() : request.invites().stream()
                                .map(i -> new CreateGroupUseCase.MemberInvite(i.name(), i.email()))
                                .toList())));

        return ResponseEntity.created(URI.create("/api/v1/groups/" + created.id())).body(created);
    }

    @GetMapping
    public List<GroupDtos.Response> list(@AuthenticationPrincipal UserId actor) {
        return getGroup.listForUser(actor).stream().map(RestMapper::toResponse).toList();
    }

    @GetMapping("/{groupId}")
    public GroupDtos.Response get(@AuthenticationPrincipal UserId actor, @PathVariable UUID groupId) {
        return RestMapper.toResponse(getGroup.get(actor, GroupId.of(groupId)));
    }

    @PatchMapping("/{groupId}")
    public GroupDtos.Response update(@AuthenticationPrincipal UserId actor,
                                     @PathVariable UUID groupId,
                                     @Valid @RequestBody GroupDtos.UpdateRequest request) {
        return RestMapper.toResponse(manageMembers.updateSettings(
                new ManageGroupMembersUseCase.UpdateSettingsCommand(actor, GroupId.of(groupId),
                        request.name(),
                        request.defaultCurrency() == null ? null : CurrencyCode.of(request.defaultCurrency()),
                        request.simplifyDebts())));
    }

    @PostMapping("/{groupId}/members")
    public GroupDtos.Response addMember(@AuthenticationPrincipal UserId actor,
                                        @PathVariable UUID groupId,
                                        @Valid @RequestBody GroupDtos.AddMemberRequest request) {
        return RestMapper.toResponse(manageMembers.addMember(
                new ManageGroupMembersUseCase.AddMemberCommand(actor, GroupId.of(groupId),
                        request.name(), request.email())));
    }

    /** La rimozione fallisce con 422 se il membro ha ancora un saldo aperto in qualche valuta. */
    @DeleteMapping("/{groupId}/members/{userId}")
    public GroupDtos.Response removeMember(@AuthenticationPrincipal UserId actor,
                                           @PathVariable UUID groupId,
                                           @PathVariable UUID userId) {
        return RestMapper.toResponse(
                manageMembers.removeMember(actor, GroupId.of(groupId), UserId.of(userId)));
    }
}
