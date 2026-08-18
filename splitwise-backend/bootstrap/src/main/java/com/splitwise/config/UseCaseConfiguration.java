package com.splitwise.config;

import com.splitwise.application.port.out.event.DomainEventPublisher;
import com.splitwise.application.port.out.notification.NotificationPort;
import com.splitwise.application.port.out.persistence.ActivityFeedPort;
import com.splitwise.application.port.out.persistence.ExpenseRepository;
import com.splitwise.application.port.out.persistence.GroupRepository;
import com.splitwise.application.port.out.persistence.LedgerQueryPort;
import com.splitwise.application.port.out.persistence.SettlementRepository;
import com.splitwise.application.port.out.persistence.UserRepository;
import com.splitwise.application.port.out.security.PasswordHasher;
import com.splitwise.application.port.out.security.TokenIssuer;
import com.splitwise.application.port.out.system.ClockPort;
import com.splitwise.application.port.out.system.IdGenerator;
import com.splitwise.application.port.out.system.TransactionRunner;
import com.splitwise.application.service.activity.ActivityService;
import com.splitwise.application.service.auth.AuthService;
import com.splitwise.application.service.balance.BalanceService;
import com.splitwise.application.service.expense.CreateExpenseService;
import com.splitwise.application.service.expense.ExpenseLifecycleService;
import com.splitwise.application.service.expense.ExpenseQueryService;
import com.splitwise.application.service.expense.UpdateExpenseService;
import com.splitwise.application.service.group.GroupService;
import com.splitwise.application.service.settlement.SettlementService;
import com.splitwise.application.service.support.GroupAccess;
import com.splitwise.application.service.support.ViewMapper;
import com.splitwise.application.service.user.UserService;
import com.splitwise.domain.split.SplitCalculator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Registrazione dei casi d'uso come bean.
 * <p>
 * I servizi applicativi sono POJO: non hanno annotazioni Spring, e sono costruiti qui a mano.
 * Costa qualche riga in piu' di una scansione automatica, e in cambio il modulo application resta
 * privo di framework, istanziabile con {@code new} nei test e leggibile come un grafo di
 * dipendenze esplicito.
 */
@Configuration
public class UseCaseConfiguration {

    @Bean
    public SplitCalculator splitCalculator() {
        return new SplitCalculator();
    }

    @Bean
    public ViewMapper viewMapper(UserRepository users) {
        return new ViewMapper(users);
    }

    @Bean
    public GroupAccess groupAccess(GroupRepository groups) {
        return new GroupAccess(groups);
    }

    @Bean
    public BalanceService balanceService(GroupAccess groupAccess, LedgerQueryPort ledger,
                                         ViewMapper viewMapper, ClockPort clock) {
        return new BalanceService(groupAccess, ledger, viewMapper, clock);
    }

    @Bean
    public CreateExpenseService createExpenseService(GroupAccess groupAccess, ExpenseRepository expenses,
                                                     SplitCalculator splitCalculator,
                                                     ActivityFeedPort activityFeed,
                                                     DomainEventPublisher events,
                                                     NotificationPort notifications,
                                                     TransactionRunner transaction,
                                                     ViewMapper viewMapper, IdGenerator ids,
                                                     ClockPort clock) {
        return new CreateExpenseService(groupAccess, expenses, splitCalculator, activityFeed, events,
                notifications, transaction, viewMapper, ids, clock);
    }

    @Bean
    public UpdateExpenseService updateExpenseService(GroupAccess groupAccess, ExpenseRepository expenses,
                                                     SplitCalculator splitCalculator,
                                                     ActivityFeedPort activityFeed,
                                                     DomainEventPublisher events,
                                                     TransactionRunner transaction,
                                                     ViewMapper viewMapper, IdGenerator ids,
                                                     ClockPort clock) {
        return new UpdateExpenseService(groupAccess, expenses, splitCalculator, activityFeed, events,
                transaction, viewMapper, ids, clock);
    }

    @Bean
    public ExpenseLifecycleService expenseLifecycleService(GroupAccess groupAccess,
                                                           ExpenseRepository expenses,
                                                           ActivityFeedPort activityFeed,
                                                           DomainEventPublisher events,
                                                           TransactionRunner transaction,
                                                           ViewMapper viewMapper, IdGenerator ids,
                                                           ClockPort clock) {
        return new ExpenseLifecycleService(groupAccess, expenses, activityFeed, events, transaction,
                viewMapper, ids, clock);
    }

    @Bean
    public ExpenseQueryService expenseQueryService(GroupAccess groupAccess, ExpenseRepository expenses,
                                                   ViewMapper viewMapper) {
        return new ExpenseQueryService(groupAccess, expenses, viewMapper);
    }

    @Bean
    public SettlementService settlementService(GroupAccess groupAccess, SettlementRepository settlements,
                                               BalanceService balanceService,
                                               ActivityFeedPort activityFeed,
                                               DomainEventPublisher events,
                                               NotificationPort notifications,
                                               TransactionRunner transaction, ViewMapper viewMapper,
                                               IdGenerator ids, ClockPort clock) {
        return new SettlementService(groupAccess, settlements, balanceService, activityFeed, events,
                notifications, transaction, viewMapper, ids, clock);
    }

    @Bean
    public GroupService groupService(GroupRepository groups, UserRepository users,
                                     LedgerQueryPort ledger, GroupAccess groupAccess,
                                     ActivityFeedPort activityFeed, DomainEventPublisher events,
                                     TransactionRunner transaction, ViewMapper viewMapper,
                                     IdGenerator ids, ClockPort clock) {
        return new GroupService(groups, users, ledger, groupAccess, activityFeed, events, transaction,
                viewMapper, ids, clock);
    }

    @Bean
    public AuthService authService(UserRepository users, PasswordHasher passwordHasher,
                                   TokenIssuer tokenIssuer, TransactionRunner transaction,
                                   IdGenerator ids, ClockPort clock) {
        return new AuthService(users, passwordHasher, tokenIssuer, transaction, ids, clock);
    }

    @Bean
    public UserService userService(UserRepository users, GroupRepository groups, LedgerQueryPort ledger,
                                   ViewMapper viewMapper, TransactionRunner transaction) {
        return new UserService(users, groups, ledger, viewMapper, transaction);
    }

    @Bean
    public ActivityService activityService(ActivityFeedPort activityFeed, GroupAccess groupAccess) {
        return new ActivityService(activityFeed, groupAccess);
    }
}
