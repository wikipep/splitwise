package com.splitwise.application.port.in.user;

import com.splitwise.application.dto.UserView;
import com.splitwise.domain.shared.CurrencyCode;
import com.splitwise.domain.user.UserId;

public interface GetCurrentUserUseCase {

    UserView current(UserId actor);

    UserView updateProfile(Command command);

    record Command(UserId actor, String name, CurrencyCode defaultCurrency, String avatarUrl, String locale) {
    }
}
