package com.splitwise.application.dto;

import com.splitwise.domain.shared.CurrencyCode;
import com.splitwise.domain.user.User;
import com.splitwise.domain.user.UserId;
import com.splitwise.domain.user.UserStatus;

public record UserView(UserId id,
                       String name,
                       String email,
                       CurrencyCode defaultCurrency,
                       String avatarUrl,
                       String locale,
                       UserStatus status) {

    public static UserView from(User user) {
        return new UserView(user.id(), user.name(), user.email().value(), user.defaultCurrency(),
                user.avatarUrl(), user.locale(), user.status());
    }
}
