package com.snapnresolve.server.complaint;

/**
 * The filters for GET /api/complaints (matches ListComplaintsParams in src/types.ts).
 * sort = priority (default), upvotes or newest.
 */
public record ComplaintFilter(
        String status,
        String category,
        String urgency,
        String building,
        String search,
        String sort,
        boolean openOnly) {
}
