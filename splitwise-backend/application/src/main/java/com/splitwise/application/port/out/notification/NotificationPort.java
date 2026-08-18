package com.splitwise.application.port.out.notification;

import com.splitwise.domain.user.UserId;

import java.util.List;
import java.util.Map;

public interface NotificationPort {

    void send(Notification notification);

    /**
     * @param recipients destinatari, gia' esclusa la persona che ha compiuto l'azione
     * @param data payload per il deep link dell'app (es. {@code expenseId}, {@code groupId})
     */
    record Notification(List<UserId> recipients, String title, String body, Map<String, String> data) {

        public Notification {
            recipients = List.copyOf(recipients);
            data = Map.copyOf(data);
        }
    }
}
