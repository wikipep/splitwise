package com.splitwise.adapter.persistence.adapter;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.splitwise.adapter.persistence.entity.ActivityEventEntity;
import com.splitwise.adapter.persistence.repository.ActivityEventJpaRepository;
import com.splitwise.adapter.persistence.repository.GroupJpaRepository;
import com.splitwise.application.common.Page;
import com.splitwise.application.common.PageQuery;
import com.splitwise.application.dto.ActivityEntry;
import com.splitwise.application.port.out.persistence.ActivityFeedPort;
import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.user.UserId;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
public class ActivityFeedAdapter implements ActivityFeedPort {

    private static final TypeReference<Map<String, String>> PAYLOAD_TYPE = new TypeReference<>() {
    };

    private final ActivityEventJpaRepository repository;
    private final GroupJpaRepository groups;
    private final ObjectMapper objectMapper;

    public ActivityFeedAdapter(ActivityEventJpaRepository repository, GroupJpaRepository groups,
                               ObjectMapper objectMapper) {
        this.repository = repository;
        this.groups = groups;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional
    public void record(ActivityEntry entry) {
        ActivityEventEntity entity = new ActivityEventEntity();
        entity.id = entry.id();
        entity.actorId = entry.actorId().value();
        entity.groupId = entry.groupId() == null ? null : entry.groupId().value();
        entity.subjectType = entry.subjectType();
        entity.subjectId = entry.subjectId();
        entity.type = entry.type();
        entity.summary = entry.summary();
        entity.payload = write(entry.payload());
        entity.at = entry.at();
        repository.save(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ActivityEntry> findForUser(UserId userId, GroupId groupId, PageQuery page) {
        // Senza gruppo indicato il feed copre tutti i gruppi di cui l'utente e' membro: il filtro
        // e' anche il controllo di accesso, non c'e' modo di leggere l'attivita' altrui.
        List<UUID> groupIds = groupId != null
                ? List.of(groupId.value())
                : groups.findAllByMember(userId.value()).stream().map(g -> g.id).toList();

        if (groupIds.isEmpty()) {
            return Page.of(List.of(), null);
        }

        Instant cursor = Cursors.decodeInstant(page.cursor());
        List<ActivityEventEntity> rows =
                repository.findFeed(groupIds, cursor, PageRequest.of(0, page.limit() + 1));

        boolean hasMore = rows.size() > page.limit();
        List<ActivityEventEntity> pageRows = hasMore ? rows.subList(0, page.limit()) : rows;
        String nextCursor = hasMore ? Cursors.encodeInstant(pageRows.getLast().at) : null;

        return Page.of(pageRows.stream().map(this::toDomain).toList(), nextCursor);
    }

    private ActivityEntry toDomain(ActivityEventEntity entity) {
        return new ActivityEntry(entity.id, UserId.of(entity.actorId),
                entity.groupId == null ? null : GroupId.of(entity.groupId),
                entity.subjectType, entity.subjectId, entity.type, entity.summary,
                read(entity.payload), entity.at);
    }

    private String write(Map<String, String> payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (Exception e) {
            return "{}";
        }
    }

    private Map<String, String> read(String json) {
        try {
            return objectMapper.readValue(json, PAYLOAD_TYPE);
        } catch (Exception e) {
            return Map.of();
        }
    }
}
