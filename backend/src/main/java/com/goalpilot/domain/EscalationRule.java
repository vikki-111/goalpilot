package com.goalpilot.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "escalation_rules")
public class EscalationRule {

    @Id
    @GeneratedValue
    private UUID id;

    @Column(name = "rule_type", nullable = false, unique = true)
    private String ruleType;

    @Column(name = "threshold_days", nullable = false)
    private int thresholdDays;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(name = "created_at")
    private Instant createdAt = Instant.now();

    protected EscalationRule() {}

    public UUID getId() { return id; }
    public String getRuleType() { return ruleType; }
    public int getThresholdDays() { return thresholdDays; }
    public boolean isActive() { return active; }
    public Instant getCreatedAt() { return createdAt; }
    public void setThresholdDays(int thresholdDays) { this.thresholdDays = thresholdDays; }
    public void setActive(boolean active) { this.active = active; }
}
