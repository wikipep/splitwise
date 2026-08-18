package com.splitwise.domain.shared;

import java.time.Instant;

/**
 * Evento di dominio. Viene raccolto dagli aggregati e pubblicato dall'application layer
 * attraverso la porta {@code DomainEventPublisher}, nella stessa transazione della scrittura
 * (pattern outbox): nessun evento senza commit, nessun commit senza evento.
 */
public interface DomainEvent {

    /** Tipo stabile dell'evento, usato come discriminante nella outbox. */
    String type();

    /** Identificativo dell'aggregato che ha prodotto l'evento. */
    String aggregateId();

    Instant occurredAt();
}
