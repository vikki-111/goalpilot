package com.goalpilot.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "checkin_comments")
public class CheckinComment {

    @Id
    @GeneratedValue
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "achievement_id")
    private Achievement achievement;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "manager_id")
    private Profile manager;

    @Column(nullable = false)
    private String comment;

    @Column(name = "created_at")
    private Instant createdAt = Instant.now();

    protected CheckinComment() {}

    public CheckinComment(Achievement achievement, Profile manager, String comment) {
        this.achievement = achievement;
        this.manager = manager;
        this.comment = comment;
    }

    public UUID getId() { return id; }
    public Achievement getAchievement() { return achievement; }
    public Profile getManager() { return manager; }
    public String getComment() { return comment; }
    public Instant getCreatedAt() { return createdAt; }
}
