package com.splitwise.adapter.persistence.adapter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.splitwise.adapter.persistence.entity.OutboxEventEntity;
import com.splitwise.adapter.persistence.repository.OutboxJpaRepository;
import com.splitwise.application.port.out.event.DomainEventPublisher;
import com.splitwise.domain.shared.DomainEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Pubblicazione degli eventi tramite outbox transazionale.
 * <p>
 * L'evento viene scritto nella stessa transazione della modifica di dominio ({@code MANDATORY}:
 * se qualcuno prova a pubblicare fuori transazione, il codice fallisce subito invece di perdere
 * silenziosamente l'evento). La consegna ai consumatori avviene dopo il commit, a cura del
 * dispatcher: cosi' non puo' esistere una notifica per una spesa mai salvata, ne' una spesa
 * salvata di cui nessuno viene informato.
 */
@Component
public class OutboxEventPublisher implements DomainEventPublisher {

    private final OutboxJpaRepository repository;
    private final ObjectMapper objectMapper;

    public OutboxEventPublisher(OutboxJpaRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void publish(DomainEvent event) {
        OutboxEventEntity entity = new OutboxEventEntity();
        entity.aggregateType = event.getClass().getSimpleName();
        entity.aggregateId = event.aggregateId();
        entity.type = event.type();
        entity.payload = serialize(event);
        entity.occurredAt = event.occurredAt();
        repository.save(entity);
    }

    private String serialize(DomainEvent event) {
        try {
            return objectMapper.writeValueAsString(event);
        } catch (Exception e) {
            throw new IllegalStateException("Evento di dominio non serializzabile: " + event.type(), e);
        }
    }
}
