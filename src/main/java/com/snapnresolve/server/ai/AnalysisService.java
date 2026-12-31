package com.snapnresolve.server.ai;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import com.snapnresolve.server.complaint.Complaint;
import com.snapnresolve.server.complaint.ComplaintRepository;

/**
 * Decides department, urgency and duplicates for a new complaint.
 *
 * 1. Find open complaints in the same building from the last 48 hours (duplicate candidates).
 * 2. Ask the Python AI. If it does not answer, use the keyword rules.
 * 3. Add a line saying where the problem is.
 */
@Service
public class AnalysisService {

    /** only complaints this recent can count as the same problem */
    public static final Duration DUPLICATE_WINDOW = Duration.ofHours(48);

    private final ComplaintRepository complaints;
    private final AiClient aiClient;
    private final KeywordAnalyzer keywordAnalyzer;

    public AnalysisService(ComplaintRepository complaints, AiClient aiClient, KeywordAnalyzer keywordAnalyzer) {
        this.complaints = complaints;
        this.aiClient = aiClient;
        this.keywordAnalyzer = keywordAnalyzer;
    }

    public Analysis analyze(String description, String building, String spot) {
        List<Complaint> candidates =
                complaints.findOpenInBuildingSince(building.trim(), OffsetDateTime.now().minus(DUPLICATE_WINDOW));

        Analysis result = fromAi(aiClient.analyze(description, spot, candidates), candidates);
        if (result == null) {
            result = keywordAnalyzer.analyze(description, spot, candidates);
        }

        List<String> reasons = new ArrayList<>(result.reasons());
        boolean hasSpot = spot != null && !spot.isBlank();
        reasons.add("Location: " + building.trim() + (hasSpot ? " (" + spot.trim() + ")" : ""));
        return result.withReasons(reasons);
    }

    /** checks the AI's answer; returns null if it is missing or does not make sense */
    private Analysis fromAi(AiResult ai, List<Complaint> candidates) {
        if (ai == null
                || !Complaint.CATEGORIES.contains(ai.category())
                || !Complaint.URGENCIES.contains(ai.urgency())
                || ai.urgencyScore() == null || ai.urgencyScore() < 0 || ai.urgencyScore() > 100) {
            return null;
        }
        double confidence = ai.categoryConfidence() == null ? 0.0
                : Math.max(0.0, Math.min(1.0, ai.categoryConfidence()));

        // the duplicate must be one of the complaints we sent
        Long duplicateId = ai.duplicateId();
        Double similarity = ai.similarity();
        if (duplicateId != null && candidates.stream().noneMatch(c -> c.getId().equals(ai.duplicateId()))) {
            duplicateId = null;
            similarity = null;
        }
        List<String> reasons = ai.reasons() == null ? List.of() : ai.reasons();
        return new Analysis(ai.category(), confidence, ai.urgency(), ai.urgencyScore(), reasons,
                "ml", duplicateId, duplicateId == null ? null : similarity);
    }
}
