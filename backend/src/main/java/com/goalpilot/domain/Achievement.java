package com.goalpilot.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "achievements")
public class Achievement {

    @Id
    @GeneratedValue
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "goal_id")
    private Goal goal;

    @Enumerated(EnumType.STRING)
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.NAMED_ENUM)
    @Column(nullable = false)
    private Quarter quarter;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cycle_id")
    private Cycle cycle;

    @Column(name = "actual_value")
    private BigDecimal actualValue;
    @Column(name = "actual_date")
    private LocalDate actualDate;

    @Enumerated(EnumType.STRING)
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.NAMED_ENUM)
    private CheckinStatus status = CheckinStatus.not_started;

    private BigDecimal score;
    @Column(name = "employee_note")
    private String employeeNote;
    @Column(name = "submitted_at")
    private Instant submittedAt;
    @Column(name = "created_at")
    private Instant createdAt = Instant.now();

    protected Achievement() {}

    public static Achievement create(Goal goal, Quarter quarter, Cycle cycle) {
        Achievement a = new Achievement();
        a.goal = goal;
        a.quarter = quarter;
        a.cycle = cycle;
        return a;
    }

    public UUID getId() { return id; }
    public Goal getGoal() { return goal; }
    public Quarter getQuarter() { return quarter; }
    public Cycle getCycle() { return cycle; }
    public BigDecimal getActualValue() { return actualValue; }
    public LocalDate getActualDate() { return actualDate; }
    public CheckinStatus getStatus() { return status; }
    public BigDecimal getScore() { return score; }
    public String getEmployeeNote() { return employeeNote; }
    public Instant getSubmittedAt() { return submittedAt; }
    public Instant getCreatedAt() { return createdAt; }

    public void setActualValue(BigDecimal actualValue) { this.actualValue = actualValue; }
    public void setActualDate(LocalDate actualDate) { this.actualDate = actualDate; }
    public void setStatus(CheckinStatus status) { this.status = status; }
    public void setScore(BigDecimal score) { this.score = score; }
    public void setEmployeeNote(String employeeNote) { this.employeeNote = employeeNote; }
    public void setSubmittedAt(Instant submittedAt) { this.submittedAt = submittedAt; }
}
