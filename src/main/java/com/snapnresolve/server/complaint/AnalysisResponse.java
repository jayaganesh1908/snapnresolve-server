package com.snapnresolve.server.complaint;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * POST /api/complaints/analyze: what the AI thinks, BEFORE the complaint is saved.
 * The app shows this to the student; if "duplicate" is not null, the student can
 * upvote that complaint instead of reporting the same problem again.
 * Matches AnalysisResult in src/types.ts.
 */
public record AnalysisResponse(
        String category,
        @JsonProperty("category_confidence") Double categoryConfidence,
        String urgency,
        @JsonProperty("urgency_score") Integer urgencyScore,
        List<String> reasons,
        @JsonProperty("ai_source") String aiSource,
        ComplaintResponse duplicate,
        Double similarity) {
}
