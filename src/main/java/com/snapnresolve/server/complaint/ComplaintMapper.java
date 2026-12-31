package com.snapnresolve.server.complaint;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.snapnresolve.server.common.Viewer;
import com.snapnresolve.server.technician.Technician;
import com.snapnresolve.server.technician.TechnicianRepository;
import com.snapnresolve.server.user.User;
import com.snapnresolve.server.user.UserRepository;

/**
 * Turns Complaint rows into ComplaintResponse objects for the app.
 * It looks up names (reporter, technician) and the viewer's upvotes for a whole
 * list at once, so a list of 50 complaints needs only a few database queries.
 */
@Component
public class ComplaintMapper {

    private final ComplaintRepository complaints;
    private final UserRepository users;
    private final TechnicianRepository technicians;

    public ComplaintMapper(ComplaintRepository complaints, UserRepository users, TechnicianRepository technicians) {
        this.complaints = complaints;
        this.users = users;
        this.technicians = technicians;
    }

    public ComplaintResponse toResponse(Complaint c, Viewer viewer) {
        return toResponses(List.of(c), viewer).get(0);
    }

    public List<ComplaintResponse> toResponses(List<Complaint> list, Viewer viewer) {
        if (list.isEmpty()) {
            return List.of();
        }
        Set<Long> upvoted = new HashSet<>(complaints.findUpvotedComplaintIds(viewer.id()));

        // technician id -> technician name (the name is in the users table)
        Set<Long> techIds = new HashSet<>();
        list.forEach(c -> { if (c.getTechnicianId() != null) techIds.add(c.getTechnicianId()); });
        Map<Long, String> techNames = technicianNames(techIds);

        // only the admin sees who reported a complaint
        Map<Long, String> reporterNames = viewer.isAdmin()
                ? userNames(list.stream().map(Complaint::getReporterId).toList())
                : Map.of();

        return list.stream().map(c -> new ComplaintResponse(
                c.getId(),
                c.getDescription(),
                c.getBuilding(),
                c.getSpot(),
                c.getLatitude(),
                c.getLongitude(),
                c.getPhotoUrl(),
                c.getCategory(),
                c.getCategoryConfidence() == null ? 0.0 : Math.round(c.getCategoryConfidence() * 100) / 100.0,
                c.getUrgency(),
                c.getUrgencyScore(),
                c.getAiReasons(),
                c.getAiSource(),
                c.getDuplicateOf(),
                c.getStatus(),
                c.getTechnicianId(),
                c.getTechnicianId() == null ? null : techNames.get(c.getTechnicianId()),
                c.getProofPhotoUrl(),
                c.getProofNote(),
                c.getAdminNote(),
                c.getUpvoteCount(),
                c.priority(),
                upvoted.contains(c.getId()),
                Objects.equals(c.getReporterId(), viewer.id()),
                viewer.isAdmin() ? reporterNames.get(c.getReporterId()) : null,
                c.getCreatedAt(),
                c.getAssignedAt(),
                c.getResolvedAt())).toList();
    }

    public Map<Long, String> userNames(Collection<Long> userIds) {
        Map<Long, String> names = new HashMap<>();
        Set<Long> ids = new HashSet<>(userIds);
        ids.remove(null);
        if (!ids.isEmpty()) {
            for (User u : users.findAllById(ids)) {
                names.put(u.getId(), u.getFullName());
            }
        }
        return names;
    }

    public Map<Long, String> technicianNames(Collection<Long> technicianIds) {
        Map<Long, String> names = new HashMap<>();
        Set<Long> ids = new HashSet<>(technicianIds);
        ids.remove(null);
        if (ids.isEmpty()) {
            return names;
        }
        List<Technician> techs = technicians.findAllById(ids);
        Map<Long, String> byUser = userNames(techs.stream().map(Technician::getUserId).toList());
        for (Technician t : techs) {
            names.put(t.getId(), byUser.get(t.getUserId()));
        }
        return names;
    }
}
