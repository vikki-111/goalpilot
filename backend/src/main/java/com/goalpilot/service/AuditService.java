package com.goalpilot.service;

import tools.jackson.databind.ObjectMapper;
import com.goalpilot.domain.AuditLog;
import com.goalpilot.domain.Profile;
import com.goalpilot.repo.AuditLogRepository;
import com.goalpilot.repo.ProfileRepository;
import com.goalpilot.security.CurrentUser;
import com.goalpilot.security.SecurityService;
import com.goalpilot.web.dto.Dtos.AuditLogDto;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Audit writes are server-side only (fix #3: the client can never forge an entry).
 * There is deliberately no create endpoint; every write happens inside the service
 * method that performs the audited mutation.
 */
@Service
public class AuditService {

    private final AuditLogRepository logs;
    private final ProfileRepository profiles;
    private final SecurityService security;
    private final ObjectMapper mapper;

    public AuditService(AuditLogRepository logs, ProfileRepository profiles,
                        SecurityService security, ObjectMapper mapper) {
        this.logs = logs;
        this.profiles = profiles;
        this.security = security;
        this.mapper = mapper;
    }

    @Transactional
    public void record(CurrentUser actor, String entityType, UUID entityId, String action,
                       Object before, Object after) {
        Profile actorProfile = actor == null ? null : profiles.findById(actor.id()).orElse(null);
        logs.save(new AuditLog(actorProfile, entityType, entityId, action,
                toJson(before), toJson(after)));
    }

    @Transactional(readOnly = true)
    public List<AuditLogDto> recent(CurrentUser actor) {
        security.assertAdmin(actor);
        return logs.findTop200ByOrderByCreatedAtDesc().stream()
                .map(l -> new AuditLogDto(
                        l.getId(),
                        l.getActor() == null ? null : l.getActor().getId(),
                        l.getActor() == null ? null : l.getActor().getFullName(),
                        l.getEntityType(), l.getEntityId(), l.getAction(),
                        readJson(l.getBeforeState()), readJson(l.getAfterState()), l.getCreatedAt()))
                .toList();
    }

    private String toJson(Object value) {
        if (value == null) return null;
        try {
            return mapper.writeValueAsString(value);
        } catch (RuntimeException ex) {
            return null;
        }
    }

    private Object readJson(String json) {
        if (json == null) return null;
        try {
            return mapper.readTree(json);
        } catch (RuntimeException ex) {
            return null;
        }
    }
}
