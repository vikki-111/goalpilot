package com.goalpilot.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "profiles")
public class Profile {

    @Id
    private UUID id;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id")
    private AppUser user;

    @Column(name = "full_name", nullable = false)
    private String fullName;

    @Column(nullable = false, unique = true)
    private String email;

    @Enumerated(EnumType.STRING)
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.NAMED_ENUM)
    @Column(nullable = false)
    private UserRole role = UserRole.employee;

    private String department;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "manager_id")
    private Profile manager;

    @Column(name = "created_at")
    private Instant createdAt = Instant.now();

    protected Profile() {}

    public Profile(AppUser user, String fullName, String email, UserRole role) {
        this.user = user;
        this.fullName = fullName;
        this.email = email;
        this.role = role;
    }

    public UUID getId() { return id; }
    public AppUser getUser() { return user; }
    public String getFullName() { return fullName; }
    public String getEmail() { return email; }
    public UserRole getRole() { return role; }
    public String getDepartment() { return department; }
    public Profile getManager() { return manager; }
    public Instant getCreatedAt() { return createdAt; }

    public void setFullName(String fullName) { this.fullName = fullName; }
    public void setEmail(String email) { this.email = email; }
    public void setRole(UserRole role) { this.role = role; }
    public void setDepartment(String department) { this.department = department; }
    public void setManager(Profile manager) { this.manager = manager; }
}
