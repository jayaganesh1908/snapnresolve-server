package com.snapnresolve.server.technician;

import java.time.OffsetDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * One row of "technicians": the extra details of a user whose role is "technician".
 * The name, email and password live in the "users" table (user_id points there).
 */
@Entity
@Table(name = "technicians")
public class Technician {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, unique = true, updatable = false)
    private Long userId;

    // Electrical, Plumbing, IT Hardware, Sanitation or Maintenance
    @Column(nullable = false)
    private String department;

    private String phone;

    // the admin can switch a technician off (left the college, on leave...)
    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now();

    protected Technician() {
    }

    public Technician(Long userId, String department, String phone) {
        this.userId = userId;
        this.department = department;
        this.phone = phone;
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getDepartment() { return department; }
    public String getPhone() { return phone; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
}
