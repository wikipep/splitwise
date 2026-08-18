package com.splitwise.application.port.out.event;

import com.splitwise.domain.shared.DomainEvent;

/**
 * Pubblicazione degli eventi di dominio.
 * <p>
 * L'implementazione scrive nella outbox <b>dentro la stessa transazione</b> della modifica: la
 * consegna avviene dopo il commit. Senza questo accorgimento, una notifica push puo' annunciare
 * una spesa che il rollback ha appena cancellato.
 */
public interface DomainEventPublisher {

    void publish(DomainEvent event);
}
