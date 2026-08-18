package com.splitwise.adapter.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "activity_events")
public class ActivityEventEntity {

    @Id
    public UUID id;

    @Column(name = "actor_id", nullable = false)
    public UUID actorId;

    @Column(name = "group_id")
    public UUID groupId;

    @Column(name = "subject_type", nullable = false)
    public String subjectType;

    @Column(name = "subject_id", nullable = false)
    public String subjectId;

    @Column(nullable = false)
    public String type;

    @Column(nullable = false, columnDefinition = "text")
    public String summary;

    @Column(nullable = false, columnDefinition = "text")
    public String payload;

    @Column(name = "at", nullable = false)
    public Instant at;
}
