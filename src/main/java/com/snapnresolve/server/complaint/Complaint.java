package com.snapnresolve.server.complaint;

import java.time.OffsetDateTime;
import java.util.List;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * One row of the "complaints" table: a problem a student reported.
 *
 * Life of a complaint (status):
 *   Reported -> Assigned (admin picks a technician) -> In Progress (technician starts)
 *   -> Under Review (technician uploads a proof photo) -> Resolved (admin approves)
 *   The admin can also send it back from Under Review to In Progress.
 */
@Entity
@Table(name = "complaints")
public class Complaint {

    public static final String REPORTED = "Reported";
    public static final String ASSIGNED = "Assigned";
    public static final String IN_PROGRESS = "In Progress";
    public static final String UNDER_REVIEW = "Under Review";
    public static final String RESOLVED = "Resolved";
    public static final List<String> STATUSES = List.of(REPORTED, ASSIGNED, IN_PROGRESS, UNDER_REVIEW, RESOLVED);

    public static final List<String> CATEGORIES =
            List.of("Electrical", "Plumbing", "IT Hardware", "Sanitation", "Maintenance");
    public static final List<String> URGENCIES = List.of("High", "Medium", "Low");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "reporter_id", nullable = false, updatable = false)
    private Long reporterId;

    // ---- what the student sends
    @Column(nullable = false)
    private String description;

    @Column(nullable = false)
    private String building;

    private String spot;
    private Double latitude;
    private Double longitude;

    @Column(name = "photo_url")
    private String photoUrl;

    // ---- what the AI decides
    @Column(nullable = false)
    private String category;

    @Column(name = "category_confidence", nullable = false)
    private Double categoryConfidence = 0.0;

    @Column(nullable = false)
    private String urgency;

    @Column(name = "urgency_score", nullable = false)
    private Integer urgencyScore;

    // a Postgres text[] list, e.g. {"Safety words found: ...", "Sent to Electrical ..."}
    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "ai_reasons", nullable = false, columnDefinition = "text[]")
    private String[] aiReasons = new String[0];

    @Column(name = "ai_source", nullable = false)
    private String aiSource = "keyword";

    @Column(name = "duplicate_of")
    private Long duplicateOf;

    // ---- the work
    @Column(nullable = false)
    private String status = REPORTED;

    @Column(name = "technician_id")
    private Long technicianId;

    @Column(name = "proof_photo_url")
    private String proofPhotoUrl;

    @Column(name = "proof_note")
    private String proofNote;

    @Column(name = "admin_note")
    private String adminNote;

    // kept up to date by the database query in ComplaintRepository.refreshUpvoteCount,
    // so Java never writes it (that could overwrite an upvote made at the same moment)
    @Column(name = "upvote_count", insertable = false, updatable = false)
    private Integer upvoteCount = 0;

    // ---- dates
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now();

    @Column(name = "assigned_at")
    private OffsetDateTime assignedAt;

    @Column(name = "resolved_at")
    private OffsetDateTime resolvedAt;

    protected Complaint() {
    }

    public Complaint(Long reporterId, String description, String building, String spot,
                     Double latitude, Double longitude, String photoUrl) {
        this.reporterId = reporterId;
        this.description = description;
        this.building = building;
        this.spot = spot;
        this.latitude = latitude;
        this.longitude = longitude;
        this.photoUrl = photoUrl;
    }

    /** priority = urgency score + 5 points for every upvote (same rule as the database column) */
    public int priority() {
        return (urgencyScore == null ? 0 : urgencyScore) + 5 * (upvoteCount == null ? 0 : upvoteCount);
    }

    public boolean isResolved() {
        return RESOLVED.equals(status);
    }

    // ---- getters and setters
    public Long getId() { return id; }
    public Long getReporterId() { return reporterId; }
    public String getDescription() { return description; }
    public String getBuilding() { return building; }
    public String getSpot() { return spot; }
    public Double getLatitude() { return latitude; }
    public Double getLongitude() { return longitude; }
    public String getPhotoUrl() { return photoUrl; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public Double getCategoryConfidence() { return categoryConfidence; }
    public void setCategoryConfidence(Double categoryConfidence) { this.categoryConfidence = categoryConfidence; }
    public String getUrgency() { return urgency; }
    public void setUrgency(String urgency) { this.urgency = urgency; }
    public Integer getUrgencyScore() { return urgencyScore; }
    public void setUrgencyScore(Integer urgencyScore) { this.urgencyScore = urgencyScore; }
    public List<String> getAiReasons() { return aiReasons == null ? List.of() : List.of(aiReasons); }
    public void setAiReasons(List<String> reasons) { this.aiReasons = reasons.toArray(new String[0]); }
    public String getAiSource() { return aiSource; }
    public void setAiSource(String aiSource) { this.aiSource = aiSource; }
    public Long getDuplicateOf() { return duplicateOf; }
    public void setDuplicateOf(Long duplicateOf) { this.duplicateOf = duplicateOf; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getTechnicianId() { return technicianId; }
    public void setTechnicianId(Long technicianId) { this.technicianId = technicianId; }
    public String getProofPhotoUrl() { return proofPhotoUrl; }
    public void setProofPhotoUrl(String proofPhotoUrl) { this.proofPhotoUrl = proofPhotoUrl; }
    public String getProofNote() { return proofNote; }
    public void setProofNote(String proofNote) { this.proofNote = proofNote; }
    public String getAdminNote() { return adminNote; }
    public void setAdminNote(String adminNote) { this.adminNote = adminNote; }
    public Integer getUpvoteCount() { return upvoteCount; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public OffsetDateTime getAssignedAt() { return assignedAt; }
    public void setAssignedAt(OffsetDateTime assignedAt) { this.assignedAt = assignedAt; }
    public OffsetDateTime getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(OffsetDateTime resolvedAt) { this.resolvedAt = resolvedAt; }
}
