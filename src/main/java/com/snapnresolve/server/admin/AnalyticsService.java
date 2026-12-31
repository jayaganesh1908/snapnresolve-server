package com.snapnresolve.server.admin;

import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import org.springframework.stereotype.Service;

import com.snapnresolve.server.complaint.Complaint;
import com.snapnresolve.server.complaint.ComplaintRepository;

/**
 * Works out the admin dashboard numbers from all complaints.
 * (A college has a few hundred complaints a term, so reading them all is quick.)
 */
@Service
public class AnalyticsService {

    // our college is in India: "today" and "per day" use Indian time, even on a server abroad
    private static final ZoneId CAMPUS_ZONE = ZoneId.of("Asia/Kolkata");

    private final ComplaintRepository complaints;

    public AnalyticsService(ComplaintRepository complaints) {
        this.complaints = complaints;
    }

    public AnalyticsResponse build() {
        List<Complaint> all = complaints.findAll();
        List<Complaint> resolved = all.stream().filter(Complaint::isResolved).toList();
        List<Complaint> open = all.stream().filter(c -> !c.isResolved()).toList();
        OffsetDateTime weekAgo = OffsetDateTime.now().minusDays(7);

        long highOpen = open.stream().filter(c -> "High".equals(c.getUrgency())).count();
        long resolvedThisWeek = resolved.stream()
                .filter(c -> c.getResolvedAt() != null && c.getResolvedAt().isAfter(weekAgo)).count();
        long totalUpvotes = all.stream().mapToLong(c -> c.getUpvoteCount() == null ? 0 : c.getUpvoteCount()).sum();

        List<AnalyticsResponse.CategoryCount> byCategory = new ArrayList<>();
        List<AnalyticsResponse.CategoryHours> hoursByCategory = new ArrayList<>();
        for (String cat : Complaint.CATEGORIES) {
            byCategory.add(new AnalyticsResponse.CategoryCount(cat,
                    all.stream().filter(c -> cat.equals(c.getCategory())).count()));
            hoursByCategory.add(new AnalyticsResponse.CategoryHours(cat,
                    averageHours(resolved, c -> cat.equals(c.getCategory()))));
        }

        List<AnalyticsResponse.StatusCount> byStatus = new ArrayList<>();
        for (String status : Complaint.STATUSES) {
            byStatus.add(new AnalyticsResponse.StatusCount(status,
                    all.stream().filter(c -> status.equals(c.getStatus())).count()));
        }

        // new complaints per day for the last 14 days
        List<AnalyticsResponse.DayCount> perDay = new ArrayList<>();
        LocalDate today = LocalDate.now(CAMPUS_ZONE);
        for (int i = 13; i >= 0; i--) {
            LocalDate day = today.minusDays(i);
            long count = all.stream()
                    .filter(c -> c.getCreatedAt().atZoneSameInstant(CAMPUS_ZONE).toLocalDate().equals(day))
                    .count();
            perDay.add(new AnalyticsResponse.DayCount(day.toString(), count));
        }

        return new AnalyticsResponse(all.size(), open.size(), resolved.size(), highOpen, resolvedThisWeek,
                averageHours(resolved, c -> true), totalUpvotes, byCategory, byStatus, hoursByCategory, perDay);
    }

    /** average hours from "reported" to "resolved" (at least 1 hour each), one decimal */
    private static double averageHours(List<Complaint> resolved, Predicate<Complaint> which) {
        double avg = resolved.stream()
                .filter(which)
                .filter(c -> c.getResolvedAt() != null)
                .mapToDouble(c -> Math.max(1.0, Duration.between(c.getCreatedAt(), c.getResolvedAt()).toMinutes() / 60.0))
                .average()
                .orElse(0.0);
        return Math.round(avg * 10) / 10.0;
    }
}
