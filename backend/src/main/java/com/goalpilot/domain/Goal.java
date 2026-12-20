package com.goalpilot.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "goals")
public class Goal {

    @Id
    @GeneratedValue
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sheet_id")
    private GoalSheet sheet;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "thrust_area_id")
    private ThrustArea thrustArea;

    @Column(nullable = false)
    private String title;
    private String description;

    @Enumerated(EnumType.STRING)
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.NAMED_ENUM)
    @Column(name = "uom_type", nullable = false)
    private UomType uomType;

    @Column(name = "target_value")
    private BigDecimal targetValue;
    @Column(name = "target_date")
    private LocalDate targetDate;

    @Column(nullable = false)
    private BigDecimal weightage;

    @Column(name = "is_shared")
    private boolean shared;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "shared_parent_id")
    private Goal sharedParent;
    @Column(name = "is_readonly_title")
    private boolean readonlyTitle;
    @Column(name = "sort_order")
    private int sortOrder;
    @Column(name = "created_at")
    private Instant createdAt = Instant.now();

    protected Goal() {}

    public Goal(GoalSheet sheet, ThrustArea thrustArea, String title, String description,
                UomType uomType, BigDecimal targetValue, LocalDate targetDate, BigDecimal weightage,
                boolean shared, boolean readonlyTitle, int sortOrder) {
        this.sheet = sheet;
        this.thrustArea = thrustArea;
        this.title = title;
        this.description = description;
        this.uomType = uomType;
        this.targetValue = targetValue;
        this.targetDate = targetDate;
        this.weightage = weightage;
        this.shared = shared;
        this.readonlyTitle = readonlyTitle;
        this.sortOrder = sortOrder;
    }

    public UUID getId() { return id; }
    public GoalSheet getSheet() { return sheet; }
    public ThrustArea getThrustArea() { return thrustArea; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public UomType getUomType() { return uomType; }
    public BigDecimal getTargetValue() { return targetValue; }
    public LocalDate getTargetDate() { return targetDate; }
    public BigDecimal getWeightage() { return weightage; }
    public boolean isShared() { return shared; }
    public Goal getSharedParent() { return sharedParent; }
    public boolean isReadonlyTitle() { return readonlyTitle; }
    public int getSortOrder() { return sortOrder; }
    public Instant getCreatedAt() { return createdAt; }

    public void setTitle(String title) { this.title = title; }
    public void setDescription(String description) { this.description = description; }
    public void setWeightage(BigDecimal weightage) { this.weightage = weightage; }
    public void setSortOrder(int sortOrder) { this.sortOrder = sortOrder; }
}
