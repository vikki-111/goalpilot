package com.goalpilot.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "escalation_log")
public class EscalationLog {

    @Id
    @GeneratedValue
    private UUID id;

    @Column(name = "rule_type", nullable = false)
    private String ruleType;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id")
    private Profile employee;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "manager_id")
    private Profile manager;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cycle_id")
    private Cycle cycle;

    @Enumerated(EnumType.STRING)
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.NAMED_ENUM)
    private Quarter quarter;

    @Column(name = "escalation_level", nullable = false)
    private int escalationLevel = 1;

    @Column(nullable = false)
    private boolean resolved = false;

    @Column(name = "created_at")
    private Instant createdAt = Instant.now();

    protected EscalationLog() {}

    public EscalationLog(String ruleType, Profile employee, Profile manager, Cycle cycle,
                         Quarter quarter, int escalationLevel) {
        this.ruleType = ruleType;
        this.employee = employee;
        this.manager = manager;
        this.cycle = cycle;
        this.quarter = quarter;
        this.escalationLevel = escalationLevel;
    }

    public UUID getId() { return id; }
    public String getRuleType() { return ruleType; }
    public Profile getEmployee() { return employee; }
    public Profile getManager() { return manager; }
    public Cycle getCycle() { return cycle; }
    public Quarter getQuarter() { return quarter; }
    public int getEscalationLevel() { return escalationLevel; }
    public boolean isResolved() { return resolved; }
    public Instant getCreatedAt() { return createdAt; }

    public void setEscalationLevel(int escalationLevel) { this.escalationLevel = escalationLevel; }
    public void setResolved(boolean resolved) { this.resolved = resolved; }
}
