package com.splitwise.adapter.notification;

import com.splitwise.application.port.out.notification.NotificationPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Adapter di notifica per lo sviluppo: registra su log cio' che verrebbe inviato.
 * <p>
 * Esiste per rendere osservabile il comportamento senza dipendere da FCM/APNs. Il passaggio alla
 * consegna reale richiede di sostituire questa sola classe: destinatari, testo e payload di deep
 * link sono gia' decisi dal caso d'uso.
 */
@Component
public class LoggingNotificationAdapter implements NotificationPort {

    private static final Logger log = LoggerFactory.getLogger(LoggingNotificationAdapter.class);

    @Override
    public void send(Notification notification) {
        log.info("Notifica a {} destinatari | {} | {} | payload={}",
                notification.recipients().size(), notification.title(), notification.body(),
                notification.data());
    }
}
