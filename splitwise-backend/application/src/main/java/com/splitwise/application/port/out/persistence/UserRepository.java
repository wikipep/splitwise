package com.splitwise.application.port.out.persistence;

import com.splitwise.domain.user.Email;
import com.splitwise.domain.user.User;
import com.splitwise.domain.user.UserId;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface UserRepository {

    User save(User user);

    Optional<User> findById(UserId id);

    Optional<User> findByEmail(Email email);

    /** Risoluzione in blocco dei nomi da mostrare: evita una query per partecipante. */
    Map<UserId, User> findAllByIds(Collection<UserId> ids);

    List<User> findAllByIdsOrdered(List<UserId> ids);
}
