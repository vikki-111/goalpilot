package com.goalpilot.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "cycles")
public class Cycle {

    @Id
    @GeneratedValue
    private UUID id;

    private int year;
    private String label;

    @Column(name = "goal_setting_opens", nullable = false)
    private LocalDate goalSettingOpens;
    private LocalDate q1Opens;
    private LocalDate q2Opens;
    private LocalDate q3Opens;
    private LocalDate q4Opens;

    @Column(name = "is_active")
    private boolean active = true;

    @Column(name = "created_at")
    private Instant createdAt = Instant.now();

    public Cycle() {}

    public UUID getId() { return id; }
    public int getYear() { return year; }
    public String getLabel() { return label; }
    public LocalDate getGoalSettingOpens() { return goalSettingOpens; }
    public LocalDate getQ1Opens() { return q1Opens; }
    public LocalDate getQ2Opens() { return q2Opens; }
    public LocalDate getQ3Opens() { return q3Opens; }
    public LocalDate getQ4Opens() { return q4Opens; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public void setYear(int year) { this.year = year; }
    public void setLabel(String label) { this.label = label; }
    public void setGoalSettingOpens(LocalDate value) { this.goalSettingOpens = value; }
    public void setQ1Opens(LocalDate value) { this.q1Opens = value; }
    public void setQ2Opens(LocalDate value) { this.q2Opens = value; }
    public void setQ3Opens(LocalDate value) { this.q3Opens = value; }
    public void setQ4Opens(LocalDate value) { this.q4Opens = value; }
}
