package com.snapnresolve.server.complaint;

/**
 * Thrown when a student reports a problem that is already open in the same building.
 * The app gets 409 with the id of the existing complaint, so it can offer "Upvote it"
 * or "Submit anyway" (send the complaint again with force = true).
 */
public class DuplicateComplaintException extends RuntimeException {

    private final Long duplicateId;
    private final Double similarity;

    public DuplicateComplaintException(Long duplicateId, Double similarity) {
        super("A similar open complaint was found in this building. Please upvote it or submit anyway.");
        this.duplicateId = duplicateId;
        this.similarity = similarity;
    }

    public Long getDuplicateId() { return duplicateId; }
    public Double getSimilarity() { return similarity; }
}
