package com.snapnresolve.server.ai;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/** The JSON answer from the Python AI service's POST /analyze. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record AiResult(
        String category,
        @JsonProperty("category_confidence") Double categoryConfidence,
        String urgency,
        @JsonProperty("urgency_score") Integer urgencyScore,
        List<String> reasons,
        @JsonProperty("ai_source") String aiSource,
        @JsonProperty("duplicate_id") Long duplicateId,
        Double similarity) {
}
