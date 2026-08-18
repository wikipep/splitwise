package com.splitwise.adapter.rest;

import com.splitwise.adapter.rest.dto.AuthDtos;
import com.splitwise.adapter.rest.dto.DashboardDtos;
import com.splitwise.adapter.rest.dto.PageResponse;
import com.splitwise.adapter.rest.mapper.RestMapper;
import com.splitwise.application.common.PageQuery;
import com.splitwise.application.port.in.activity.GetActivityFeedUseCase;
import com.splitwise.application.port.in.user.GetCurrentUserUseCase;
import com.splitwise.application.port.in.user.GetUserDashboardUseCase;
import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.shared.CurrencyCode;
import com.splitwise.domain.user.UserId;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class UserController {

    private final GetCurrentUserUseCase currentUser;
    private final GetUserDashboardUseCase dashboard;
    private final GetActivityFeedUseCase activityFeed;

    public UserController(GetCurrentUserUseCase currentUser, GetUserDashboardUseCase dashboard,
                          GetActivityFeedUseCase activityFeed) {
        this.currentUser = currentUser;
        this.dashboard = dashboard;
        this.activityFeed = activityFeed;
    }

    @GetMapping("/users/me")
    public AuthDtos.UserResponse me(@AuthenticationPrincipal UserId actor) {
        return RestMapper.toResponse(currentUser.current(actor));
    }

    @PatchMapping("/users/me")
    public AuthDtos.UserResponse updateProfile(@AuthenticationPrincipal UserId actor,
                                               @Valid @RequestBody AuthDtos.UpdateProfileRequest request) {
        return RestMapper.toResponse(currentUser.updateProfile(new GetCurrentUserUseCase.Command(
                actor, request.name(),
                request.defaultCurrency() == null ? null : CurrencyCode.of(request.defaultCurrency()),
                request.avatarUrl(), request.locale())));
    }

    @GetMapping("/users/me/dashboard")
    public DashboardDtos.DashboardResponse dashboard(@AuthenticationPrincipal UserId actor) {
        return RestMapper.toResponse(dashboard.dashboard(actor));
    }

    @GetMapping("/activity")
    public PageResponse<DashboardDtos.ActivityResponse> activity(
            @AuthenticationPrincipal UserId actor,
            @RequestParam(required = false) UUID groupId,
            @RequestParam(required = false, defaultValue = "50") int limit,
            @RequestParam(required = false) String cursor) {

        return PageResponse.from(
                activityFeed.feed(actor, groupId == null ? null : GroupId.of(groupId),
                        new PageQuery(limit, cursor)),
                RestMapper::toResponse);
    }
}
