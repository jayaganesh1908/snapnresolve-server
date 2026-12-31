package com.snapnresolve.server.complaint;

import java.time.OffsetDateTime;

import com.fasterxml.jackson.annotation.JsonProperty;

/** One step of the tracker on the complaint page (matches StatusHistory in src/types.ts). */
public record HistoryResponse(
        Long id,
        String status,
        String note,
        @JsonProperty("changed_by_name") String changedByName,
        @JsonProperty("created_at") OffsetDateTime createdAt) {
}
