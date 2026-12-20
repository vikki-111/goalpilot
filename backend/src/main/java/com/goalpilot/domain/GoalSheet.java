package com.goalpilot.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "goal_sheets")
public class GoalSheet {

    @Id
    @GeneratedValue
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id")
    private Profile employee;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cycle_id")
    private Cycle cycle;

    @Enumerated(EnumType.STRING)
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.NAMED_ENUM)
    private GoalStatus status = GoalStatus.draft;

    @Column(name = "submitted_at")
    private Instant submittedAt;
    @Column(name = "approved_at")
    private Instant approvedAt;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "approved_by")
    private Profile approvedBy;
    @Column(name = "manager_comment")
    private String managerComment;
    @Column(name = "locked_at")
    private Instant lockedAt;
    @Column(name = "created_at")
    private Instant createdAt = Instant.now();

    protected GoalSheet() {}

    public GoalSheet(Profile employee, Cycle cycle, GoalStatus status) {
        this.employee = employee;
        this.cycle = cycle;
        this.status = status;
    }

    public UUID getId() { return id; }
    public Profile getEmployee() { return employee; }
    public Cycle getCycle() { return cycle; }
    public GoalStatus getStatus() { return status; }
    public Instant getSubmittedAt() { return submittedAt; }
    public Instant getApprovedAt() { return approvedAt; }
    public Profile getApprovedBy() { return approvedBy; }
    public String getManagerComment() { return managerComment; }
    public Instant getLockedAt() { return lockedAt; }
    public Instant getCreatedAt() { return createdAt; }

    public void setStatus(GoalStatus status) { this.status = status; }
    public void setSubmittedAt(Instant submittedAt) { this.submittedAt = submittedAt; }
    public void setApprovedAt(Instant approvedAt) { this.approvedAt = approvedAt; }
    public void setApprovedBy(Profile approvedBy) { this.approvedBy = approvedBy; }
    public void setManagerComment(String managerComment) { this.managerComment = managerComment; }
    public void setLockedAt(Instant lockedAt) { this.lockedAt = lockedAt; }
}
