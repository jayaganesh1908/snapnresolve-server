package com.snapnresolve.server.complaint;

import java.time.OffsetDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * One row of "status_history": every time a complaint changes, we add a row.
 * The complaint page shows these rows as a tracker (Reported -> Assigned -> ...).
 */
@Entity
@Table(name = "status_history")
public class StatusHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "complaint_id", nullable = false)
    private Long complaintId;

    @Column(nullable = false)
    private String status;

    private String note;

    // the user who made the change
    @Column(name = "changed_by")
    private Long changedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now();

    protected StatusHistory() {
    }

    public StatusHistory(Long complaintId, String status, String note, Long changedBy) {
        this.complaintId = complaintId;
        this.status = status;
        this.note = note;
        this.changedBy = changedBy;
    }

    public Long getId() { return id; }
    public Long getComplaintId() { return complaintId; }
    public String getStatus() { return status; }
    public String getNote() { return note; }
    public Long getChangedBy() { return changedBy; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
}
