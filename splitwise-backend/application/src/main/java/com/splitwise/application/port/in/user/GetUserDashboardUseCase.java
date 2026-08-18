package com.splitwise.application.port.in.user;

import com.splitwise.application.dto.DashboardView;
import com.splitwise.domain.user.UserId;

public interface GetUserDashboardUseCase {

    DashboardView dashboard(UserId actor);
}
