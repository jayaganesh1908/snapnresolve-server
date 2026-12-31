package com.snapnresolve.server.complaint;

import java.time.OffsetDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * One complaint as the app sees it. The names match Rohit's Complaint type in src/types.ts.
 *
 * Some fields depend on who is asking:
 *   has_upvoted   - did THIS user upvote it?
 *   is_mine       - did THIS user report it?
 *   reporter_name - only the admin sees who reported it (null for everyone else)
 */
public record ComplaintResponse(
        Long id,
        String description,
        String building,
        String spot,
        Double latitude,
        Double longitude,
        @JsonProperty("photo_url") String photoUrl,
        String category,
        @JsonProperty("category_confidence") Double categoryConfidence,
        String urgency,
        @JsonProperty("urgency_score") Integer urgencyScore,
        @JsonProperty("ai_reasons") List<String> aiReasons,
        @JsonProperty("ai_source") String aiSource,
        @JsonProperty("duplicate_of") Long duplicateOf,
        String status,
        @JsonProperty("technician_id") Long technicianId,
        @JsonProperty("technician_name") String technicianName,
        @JsonProperty("proof_photo_url") String proofPhotoUrl,
        @JsonProperty("proof_note") String proofNote,
        @JsonProperty("admin_note") String adminNote,
        @JsonProperty("upvote_count") Integer upvoteCount,
        @JsonProperty("priority_score") Integer priorityScore,
        @JsonProperty("has_upvoted") boolean hasUpvoted,
        @JsonProperty("is_mine") boolean isMine,
        @JsonProperty("reporter_name") String reporterName,
        @JsonProperty("created_at") OffsetDateTime createdAt,
        @JsonProperty("assigned_at") OffsetDateTime assignedAt,
        @JsonProperty("resolved_at") OffsetDateTime resolvedAt) {
}
