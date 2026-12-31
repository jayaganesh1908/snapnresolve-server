package com.snapnresolve.server.technician;

import com.fasterxml.jackson.annotation.JsonProperty;

/** One technician for the admin's list (matches Technician in src/types.ts, plus email and user_id). */
public record TechnicianResponse(
        Long id,
        @JsonProperty("user_id") Long userId,
        String name,
        String email,
        String department,
        String phone,
        @JsonProperty("is_active") boolean isActive,
        @JsonProperty("open_tickets") long openTickets) {
}
