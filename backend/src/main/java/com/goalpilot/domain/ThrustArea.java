package com.goalpilot.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "thrust_areas")
public class ThrustArea {

    @Id
    @GeneratedValue
    private UUID id;

    private String name;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cycle_id")
    private Cycle cycle;

    @Column(name = "created_at")
    private Instant createdAt = Instant.now();

    protected ThrustArea() {}

    public UUID getId() { return id; }
    public String getName() { return name; }
    public Cycle getCycle() { return cycle; }
}
