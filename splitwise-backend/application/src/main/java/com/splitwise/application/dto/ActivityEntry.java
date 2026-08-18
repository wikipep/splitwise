package com.splitwise.application.dto;

import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.user.UserId;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Voce del registro attivita'. Il testo viene composto al momento della scrittura: e' una
 * scelta deliberata: rende il feed leggibile anche quando la spesa a cui si riferisce e' stata
 * nel frattempo modificata o eliminata.
 */
public record ActivityEntry(UUID id,
                            UserId actorId,
                            GroupId groupId,
                            String subjectType,
                            String subjectId,
                            String type,
                            String summary,
                            Map<String, String> payload,
                            Instant at) {

    public ActivityEntry {
        payload = payload == null ? Map.of() : Map.copyOf(payload);
    }
}
