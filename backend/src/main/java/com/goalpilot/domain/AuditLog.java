package com.goalpilot.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.ColumnTransformer;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "audit_log")
public class AuditLog {

    @Id
    @GeneratedValue
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_id")
    private Profile actor;

    @Column(name = "entity_type", nullable = false)
    private String entityType;

    @Column(name = "entity_id", nullable = false)
    private UUID entityId;

    @Column(nullable = false)
    private String action;

    /**
     * JSON snapshots are stored as text and cast to jsonb by the database column.
     * Keeping them as String avoids coupling the entity to a particular Jackson tree
     * type (the JSON mapper and the web layer can use different Jackson majors).
     */
    @Column(name = "before_state", columnDefinition = "jsonb")
    @ColumnTransformer(write = "?::jsonb")
    private String beforeState;

    @Column(name = "after_state", columnDefinition = "jsonb")
    @ColumnTransformer(write = "?::jsonb")
    private String afterState;

    @Column(name = "created_at")
    private Instant createdAt = Instant.now();

    protected AuditLog() {}

    public AuditLog(Profile actor, String entityType, UUID entityId, String action,
                    String beforeState, String afterState) {
        this.actor = actor;
        this.entityType = entityType;
        this.entityId = entityId;
        this.action = action;
        this.beforeState = beforeState;
        this.afterState = afterState;
    }

    public UUID getId() { return id; }
    public Profile getActor() { return actor; }
    public String getEntityType() { return entityType; }
    public UUID getEntityId() { return entityId; }
    public String getAction() { return action; }
    public String getBeforeState() { return beforeState; }
    public String getAfterState() { return afterState; }
    public Instant getCreatedAt() { return createdAt; }
}
