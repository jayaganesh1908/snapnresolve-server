package com.snapnresolve.server.admin;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

/** GET /api/admin/analytics: the numbers for the admin's charts (matches Analytics in src/types.ts). */
public record AnalyticsResponse(
        long total,
        long open,
        long resolved,
        @JsonProperty("high_open") long highOpen,
        @JsonProperty("resolved_this_week") long resolvedThisWeek,
        @JsonProperty("avg_resolution_hours") double avgResolutionHours,
        @JsonProperty("total_upvotes") long totalUpvotes,
        @JsonProperty("by_category") List<CategoryCount> byCategory,
        @JsonProperty("by_status") List<StatusCount> byStatus,
        @JsonProperty("avg_resolution_by_category") List<CategoryHours> avgResolutionByCategory,
        @JsonProperty("per_day") List<DayCount> perDay) {

    public record CategoryCount(String category, long count) {}

    public record StatusCount(String status, long count) {}

    public record CategoryHours(String category, double hours) {}

    public record DayCount(String date, long count) {}
}
