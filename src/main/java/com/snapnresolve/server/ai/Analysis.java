package com.snapnresolve.server.ai;

import java.util.List;

/**
 * The result of analysing one complaint, from the Python AI ("ml")
 * or from the keyword rules ("keyword") when the AI cannot be reached.
 *
 * duplicateId / similarity: an open complaint in the same building that looks
 * like the same problem (both null when there is none).
 */
public record Analysis(
        String category,
        double categoryConfidence,
        String urgency,
        int urgencyScore,
        List<String> reasons,
        String aiSource,
        Long duplicateId,
        Double similarity) {

    public Analysis withReasons(List<String> newReasons) {
        return new Analysis(category, categoryConfidence, urgency, urgencyScore, newReasons,
                aiSource, duplicateId, similarity);
    }
}
