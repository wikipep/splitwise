package com.splitwise.application.service.settlement;

import com.splitwise.application.common.NotFoundException;
import com.splitwise.application.dto.ActivityEntry;
import com.splitwise.application.dto.GroupBalancesView;
import com.splitwise.application.dto.RecordSettlementResult;
import com.splitwise.application.dto.SettlementView;
import com.splitwise.application.port.in.settlement.DeleteSettlementUseCase;
import com.splitwise.application.port.in.settlement.RecordSettlementUseCase;
import com.splitwise.application.port.out.event.DomainEventPublisher;
import com.splitwise.application.port.out.notification.NotificationPort;
import com.splitwise.application.port.out.persistence.ActivityFeedPort;
import com.splitwise.application.port.out.persistence.SettlementRepository;
import com.splitwise.application.port.out.system.ClockPort;
import com.splitwise.application.port.out.system.IdGenerator;
import com.splitwise.application.port.out.system.TransactionRunner;
import com.splitwise.application.service.balance.BalanceService;
import com.splitwise.application.service.support.GroupAccess;
import com.splitwise.application.service.support.ViewMapper;
import com.splitwise.domain.group.Group;
import com.splitwise.domain.ledger.Settlement;
import com.splitwise.domain.ledger.SettlementId;
import com.splitwise.domain.ledger.event.SettlementEvent;
import com.splitwise.domain.shared.Money;
import com.splitwise.domain.user.User;
import com.splitwise.domain.user.UserId;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Registrazione e annullamento dei rimborsi.
 * <p>
 * Sul pagamento superiore al dovuto la scelta e' la stessa di Splitwise: si accetta e si genera
 * un credito nella direzione opposta, avvisando l'utente. Rifiutarlo bloccherebbe casi legittimi
 * (si paga una cifra tonda, si anticipa il prossimo giro) per un problema che l'utente sa gestire.
 */
public class SettlementService implements RecordSettlementUseCase, DeleteSettlementUseCase {

    private final GroupAccess groupAccess;
    private final SettlementRepository settlements;
    private final BalanceService balanceService;
    private final ActivityFeedPort activityFeed;
    private final DomainEventPublisher events;
    private final NotificationPort notifications;
    private final TransactionRunner transaction;
    private final ViewMapper viewMapper;
    private final IdGenerator ids;
    private final ClockPort clock;

    public SettlementService(GroupAccess groupAccess, SettlementRepository settlements,
                             BalanceService balanceService, ActivityFeedPort activityFeed,
                             DomainEventPublisher events, NotificationPort notifications,
                             TransactionRunner transaction, ViewMapper viewMapper,
                             IdGenerator ids, ClockPort clock) {
        this.groupAccess = groupAccess;
        this.settlements = settlements;
        this.balanceService = balanceService;
        this.activityFeed = activityFeed;
        this.events = events;
        this.notifications = notifications;
        this.transaction = transaction;
        this.viewMapper = viewMapper;
        this.ids = ids;
        this.clock = clock;
    }

    @Override
    public RecordSettlementResult record(Command command) {
        Group group = groupAccess.requireMembership(command.groupId(), command.actor());
        group.requireMembers(List.of(command.fromUserId(), command.toUserId()));

        GroupBalancesView before = balanceService.balancesOf(group, command.fromUserId());
        List<RecordSettlementResult.Warning> warnings =
                checkOverpayment(before, command.fromUserId(), command.amount());

        Instant now = clock.now();
        Settlement settlement = Settlement.record(SettlementId.of(ids.newId()), group.id(),
                command.fromUserId(), command.toUserId(), command.amount(), command.settledOn(),
                command.method(), command.notes(), command.actor(), now);

        Settlement saved = transaction.inTransaction(() -> {
            Settlement persisted = settlements.save(settlement);
            activityFeed.record(activityEntry(persisted, command.actor(), now, "settlement.recorded"));
            events.publish(new SettlementEvent.Recorded(persisted.id(), group.id(), command.actor(),
                    persisted.fromUserId(), persisted.toUserId(), persisted.amount(), now));
            return persisted;
        });

        notifyCounterpart(group, saved, command.actor());

        GroupBalancesView after = balanceService.balancesOf(group, command.actor());
        return new RecordSettlementResult(viewMapper.toView(saved), after, warnings);
    }

    @Override
    public void delete(UserId actor, SettlementId settlementId) {
        Settlement existing = settlements.findById(settlementId)
                .orElseThrow(() -> NotFoundException.settlement(settlementId));
        Group group = groupAccess.requireMembership(
                existing.groupId().orElseThrow(() -> NotFoundException.settlement(settlementId)), actor);

        Instant now = clock.now();
        Settlement deleted = existing.softDelete();

        transaction.inTransaction(() -> {
            Settlement persisted = settlements.save(deleted);
            activityFeed.record(activityEntry(persisted, actor, now, "settlement.deleted"));
            events.publish(new SettlementEvent.Deleted(persisted.id(), group.id(), actor,
                    persisted.fromUserId(), persisted.toUserId(), persisted.amount(), now));
            return persisted;
        });
    }

    /**
     * Confronta l'importo con il debito effettivo di chi paga, nella valuta del rimborso.
     * Non blocca: segnala.
     */
    private List<RecordSettlementResult.Warning> checkOverpayment(GroupBalancesView balances,
                                                                 UserId payer, Money amount) {
        List<RecordSettlementResult.Warning> warnings = new ArrayList<>();

        Money owedByPayer = balances.currencies().stream()
                .filter(c -> c.currency().equals(amount.currency()))
                .flatMap(c -> c.net().stream())
                .filter(b -> b.user().id().equals(payer))
                .map(GroupBalancesView.BalanceView::amount)
                .findFirst()
                .orElse(Money.zero(amount.currency()));

        // Saldo negativo = debito. Un saldo positivo o nullo significa che non c'e' nulla da saldare.
        Money debt = owedByPayer.isNegative() ? owedByPayer.negate() : Money.zero(amount.currency());
        if (amount.isGreaterThan(debt)) {
            warnings.add(RecordSettlementResult.Warning.overpayment(
                    "Il rimborso di %s supera il dovuto (%s): la differenza diventa un credito"
                            .formatted(amount, debt)));
        }
        return warnings;
    }

    private ActivityEntry activityEntry(Settlement settlement, UserId actor, Instant now, String type) {
        Map<UserId, User> resolved = viewMapper.resolve(
                List.of(actor, settlement.fromUserId(), settlement.toUserId()));
        String verb = type.equals("settlement.deleted") ? "ha annullato il rimborso di" : "ha registrato";
        return new ActivityEntry(ids.newId(), actor, settlement.groupId().orElse(null),
                "SETTLEMENT", settlement.id().toString(), type,
                "%s %s %s da %s a %s".formatted(
                        viewMapper.ref(actor, resolved).name(), verb, settlement.amount(),
                        viewMapper.ref(settlement.fromUserId(), resolved).name(),
                        viewMapper.ref(settlement.toUserId(), resolved).name()),
                Map.of("settlementId", settlement.id().toString()), now);
    }

    private void notifyCounterpart(Group group, Settlement settlement, UserId actor) {
        List<UserId> recipients = List.of(settlement.fromUserId(), settlement.toUserId()).stream()
                .filter(id -> !id.equals(actor))
                .toList();
        if (recipients.isEmpty()) {
            return;
        }
        Map<UserId, User> resolved = viewMapper.resolve(List.of(actor));
        notifications.send(new NotificationPort.Notification(recipients,
                "Rimborso registrato in " + group.name(),
                "%s ha registrato un rimborso di %s".formatted(
                        viewMapper.ref(actor, resolved).name(), settlement.amount()),
                Map.of("groupId", group.id().toString(), "settlementId", settlement.id().toString())));
    }
}
