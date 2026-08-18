package com.splitwise.adapter.persistence.outbox;

import com.splitwise.adapter.persistence.entity.OutboxEventEntity;
import com.splitwise.adapter.persistence.repository.OutboxJpaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * Consegna gli eventi accumulati nella outbox.
 * <p>
 * In questa versione li ripubblica sul bus applicativo di Spring, che e' quanto basta a un
 * deployment singolo. Sostituendo il corpo di {@code dispatch} con una produzione su Kafka o
 * RabbitMQ, nessun'altra parte del sistema cambia: gli eventi sono gia' persistiti, ordinati e
 * marcati come consegnati.
 */
@Component
public class OutboxDispatcher {

    private static final Logger log = LoggerFactory.getLogger(OutboxDispatcher.class);

    private final OutboxJpaRepository repository;
    private final ApplicationEventPublisher publisher;

    public OutboxDispatcher(OutboxJpaRepository repository, ApplicationEventPublisher publisher) {
        this.repository = repository;
        this.publisher = publisher;
    }

    @Scheduled(fixedDelayString = "${splitwise.outbox.dispatch-interval-ms:2000}")
    @Transactional
    public void dispatch() {
        List<OutboxEventEntity> pending = repository.findTop100ByPublishedAtIsNullOrderByIdAsc();
        if (pending.isEmpty()) {
            return;
        }
        for (OutboxEventEntity event : pending) {
            publisher.publishEvent(new OutboxMessage(event.type, event.aggregateType,
                    event.aggregateId, event.payload, event.occurredAt));
            event.publishedAt = Instant.now();
        }
        log.debug("Consegnati {} eventi dalla outbox", pending.size());
    }

    /** Messaggio consegnato ai consumatori interni. */
    public record OutboxMessage(String type, String aggregateType, String aggregateId,
                                String payload, Instant occurredAt) {
    }
}
