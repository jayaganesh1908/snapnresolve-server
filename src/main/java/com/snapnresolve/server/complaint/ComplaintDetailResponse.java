package com.snapnresolve.server.complaint;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

/**
 * GET /api/complaints/{id}: all the complaint fields plus its "history" list.
 * @JsonUnwrapped puts the complaint fields at the top level (not inside a "complaint" object),
 * so it matches ComplaintDetail = Complaint & { history } in src/types.ts.
 */
public record ComplaintDetailResponse(
        @JsonUnwrapped ComplaintResponse complaint,
        List<HistoryResponse> history) {
}
