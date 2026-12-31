package com.snapnresolve.server.complaint;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.snapnresolve.server.common.Viewer;
import com.snapnresolve.server.photo.PhotoService;
import com.snapnresolve.server.technician.Technician;
import com.snapnresolve.server.technician.TechnicianRepository;
import com.snapnresolve.server.user.UserRepository;

/**
 * All the rules for moving a complaint through its life, in one place:
 *
 *   Reported --(admin assigns a technician)--> Assigned
 *   Assigned --(technician starts)----------> In Progress
 *   In Progress --(technician sends proof)--> Under Review
 *   Under Review --(admin approves)---------> Resolved
 *   Under Review --(admin sends it back)----> In Progress
 *
 * The admin can also change status, category and note directly (PATCH), but the
 * database rules still apply: only "Reported" can be without a technician, and
 * "Under Review" / "Resolved" need a proof photo.
 */
@Service
public class WorkflowService {

    private final ComplaintRepository complaints;
    private final StatusHistoryRepository history;
    private final TechnicianRepository technicians;
    private final UserRepository users;
    private final PhotoService photoService;
    private final ComplaintMapper mapper;
    private final ComplaintService complaintService;

    public WorkflowService(ComplaintRepository complaints, StatusHistoryRepository history,
                           TechnicianRepository technicians, UserRepository users, PhotoService photoService,
                           ComplaintMapper mapper, ComplaintService complaintService) {
        this.complaints = complaints;
        this.history = history;
        this.technicians = technicians;
        this.users = users;
        this.photoService = photoService;
        this.mapper = mapper;
        this.complaintService = complaintService;
    }

    // =================================================================== admin

    /**
     * PATCH /api/admin/complaints/{id}   any of: status, technician_id, category, admin_note
     * Giving a technician to a "Reported" complaint makes it "Assigned".
     * "technician_id": null takes the technician away (the complaint goes back to "Reported").
     */
    @Transactional
    public ComplaintResponse adminUpdate(Long id, Map<String, Object> body, Viewer admin) {
        Complaint c = complaintService.find(id);
        OffsetDateTime now = OffsetDateTime.now();

        // read the body
        String newStatus = text(body, "status");
        if (newStatus != null && !Complaint.STATUSES.contains(newStatus)) {
            throw bad("Status must be one of: " + String.join(", ", Complaint.STATUSES) + ".");
        }
        String newCategory = text(body, "category");
        if (newCategory != null && !Complaint.CATEGORIES.contains(newCategory)) {
            throw bad("Category must be one of: " + String.join(", ", Complaint.CATEGORIES) + ".");
        }
        boolean techGiven = body.containsKey("technician_id");
        Long newTechId = techGiven ? number(body.get("technician_id")) : c.getTechnicianId();
        boolean noteGiven = body.containsKey("admin_note");
        String newNote = noteGiven ? text(body, "admin_note") : c.getAdminNote();

        // work out the next status
        boolean techChanged = !Objects.equals(newTechId, c.getTechnicianId());
        String nextStatus = newStatus != null ? newStatus : c.getStatus();
        if (newStatus == null && techChanged) {
            if (newTechId != null && Complaint.REPORTED.equals(c.getStatus())) nextStatus = Complaint.ASSIGNED;
            if (newTechId == null) nextStatus = Complaint.REPORTED;
        }

        // check the rules
        Technician tech = null;
        if (newTechId != null && techChanged) {
            tech = technicians.findById(newTechId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Selected technician was not found."));
            if (!tech.isActive()) throw bad("This technician is switched off. Choose another technician.");
        }
        if (newTechId == null && !Complaint.REPORTED.equals(nextStatus)) {
            throw bad("Assign a technician before setting status to \"" + nextStatus + "\".");
        }
        if ((Complaint.UNDER_REVIEW.equals(nextStatus) || Complaint.RESOLVED.equals(nextStatus))
                && c.getProofPhotoUrl() == null) {
            throw bad("A proof photo of the finished work is needed before \"" + nextStatus + "\".");
        }

        // apply
        boolean statusChanged = !nextStatus.equals(c.getStatus());
        boolean categoryChanged = newCategory != null && !newCategory.equals(c.getCategory());
        c.setTechnicianId(newTechId);
        if (techChanged) c.setAssignedAt(newTechId == null ? null : now);
        if (categoryChanged) c.setCategory(newCategory);
        if (noteGiven) c.setAdminNote(newNote);
        c.setStatus(nextStatus);
        if (Complaint.RESOLVED.equals(nextStatus)) {
            if (c.getResolvedAt() == null) c.setResolvedAt(now);
        } else {
            c.setResolvedAt(null);
        }

        // tracker line
        List<String> parts = new ArrayList<>();
        if (techChanged && tech != null) {
            parts.add("Assigned to " + userName(tech.getUserId()) + " (" + tech.getDepartment() + ").");
        }
        if (techChanged && newTechId == null) parts.add("Technician removed.");
        if (categoryChanged) parts.add("Category changed to " + newCategory + ".");
        if (noteGiven && newNote != null) parts.add(newNote);
        if (statusChanged || techChanged || categoryChanged || (noteGiven && newNote != null)) {
            String note = parts.isEmpty() ? "Status changed to " + nextStatus + "." : String.join(" ", parts);
            history.save(new StatusHistory(c.getId(), c.getStatus(), note, admin.id()));
        }
        return mapper.toResponse(complaints.save(c), admin);
    }

    /** POST /api/admin/complaints/{id}/approve: the proof photo is fine, close the complaint */
    @Transactional
    public ComplaintResponse approve(Long id, String note, Viewer admin) {
        Complaint c = complaintService.find(id);
        if (!Complaint.UNDER_REVIEW.equals(c.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only complaints that are Under Review can be approved.");
        }
        c.setStatus(Complaint.RESOLVED);
        c.setResolvedAt(OffsetDateTime.now());
        String clean = blankToNull(note);
        if (clean != null) c.setAdminNote(clean);
        history.save(new StatusHistory(c.getId(), Complaint.RESOLVED,
                "Work checked and approved." + (clean == null ? "" : " " + clean), admin.id()));
        return mapper.toResponse(complaints.save(c), admin);
    }

    /** POST /api/admin/complaints/{id}/reject: the work is not done properly, send it back */
    @Transactional
    public ComplaintResponse reject(Long id, String note, Viewer admin) {
        Complaint c = complaintService.find(id);
        if (!Complaint.UNDER_REVIEW.equals(c.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only complaints that are Under Review can be sent back.");
        }
        String reason = blankToNull(note);
        if (reason == null || reason.length() < 3) {
            throw bad("Please write what still needs to be fixed.");
        }
        c.setStatus(Complaint.IN_PROGRESS);
        c.setAdminNote(reason);
        history.save(new StatusHistory(c.getId(), Complaint.IN_PROGRESS, "Sent back to the technician: " + reason, admin.id()));
        return mapper.toResponse(complaints.save(c), admin);
    }

    /** POST /api/admin/complaints/{id}/proof: the admin uploads a proof photo (status does not change) */
    @Transactional
    public ComplaintResponse adminProof(Long id, MultipartFile photo, Viewer admin) {
        Complaint c = complaintService.find(id);
        c.setProofPhotoUrl(photoService.upload(photo, PhotoService.KIND_PROOF).url());
        history.save(new StatusHistory(c.getId(), c.getStatus(), "Proof photo uploaded by the admin.", admin.id()));
        return mapper.toResponse(complaints.save(c), admin);
    }

    // ============================================================== technician

    /** GET /api/technician/complaints: my jobs, open ones first (highest priority first) */
    public List<ComplaintResponse> myJobs(Viewer viewer) {
        Technician me = currentTechnician(viewer, false);
        List<Complaint> jobs = new ArrayList<>(complaints.findByTechnicianId(me.getId()));
        jobs.sort(Comparator.comparing(Complaint::isResolved)
                .thenComparing(Comparator.comparingInt(Complaint::priority).reversed())
                .thenComparing(Complaint::getCreatedAt, Comparator.reverseOrder()));
        return mapper.toResponses(jobs, viewer);
    }

    /** POST /api/technician/complaints/{id}/start */
    @Transactional
    public ComplaintResponse start(Long id, Viewer viewer) {
        Technician me = currentTechnician(viewer, true);
        Complaint c = myJob(id, me);
        if (!Complaint.ASSIGNED.equals(c.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only jobs that are Assigned can be started.");
        }
        c.setStatus(Complaint.IN_PROGRESS);
        history.save(new StatusHistory(c.getId(), Complaint.IN_PROGRESS,
                "Work started by " + userName(me.getUserId()) + ".", viewer.id()));
        return mapper.toResponse(complaints.save(c), viewer);
    }

    /**
     * POST /api/technician/complaints/{id}/finish   proof photo (file, or proof_photo_url) + optional note
     * The job goes to "Under Review" and waits for the admin.
     */
    @Transactional
    public ComplaintResponse finish(Long id, String proofPhotoUrl, String note, MultipartFile photo, Viewer viewer) {
        Technician me = currentTechnician(viewer, true);
        Complaint c = myJob(id, me);
        if (!Complaint.IN_PROGRESS.equals(c.getStatus()) && !Complaint.ASSIGNED.equals(c.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Only jobs that are Assigned or In Progress can be finished.");
        }
        String url;
        if (photo != null && !photo.isEmpty()) {
            url = photoService.upload(photo, PhotoService.KIND_PROOF).url();
        } else if (proofPhotoUrl != null && proofPhotoUrl.startsWith("https://res.cloudinary.com/")) {
            url = proofPhotoUrl;
        } else {
            throw bad("Please add a photo of the finished work.");
        }
        String cleanNote = blankToNull(note);
        if (cleanNote != null && cleanNote.length() > 500) {
            throw bad("The note is too long (max 500 characters).");
        }
        c.setProofPhotoUrl(url);
        c.setProofNote(cleanNote);
        c.setStatus(Complaint.UNDER_REVIEW);
        history.save(new StatusHistory(c.getId(), Complaint.UNDER_REVIEW,
                "Work finished by " + userName(me.getUserId()) + ". Waiting for the admin to check the proof photo."
                        + (cleanNote == null ? "" : " Note: " + cleanNote), viewer.id()));
        return mapper.toResponse(complaints.save(c), viewer);
    }

    // ================================================================= helpers

    private Technician currentTechnician(Viewer viewer, boolean mustBeActive) {
        Technician me = technicians.findByUserId(viewer.id())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "This account is not a technician."));
        if (mustBeActive && !me.isActive()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Your technician account is switched off. Please contact the admin.");
        }
        return me;
    }

    private Complaint myJob(Long id, Technician me) {
        Complaint c = complaintService.find(id);
        if (!Objects.equals(c.getTechnicianId(), me.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This job is not assigned to you.");
        }
        return c;
    }

    private String userName(Long userId) {
        return users.findById(userId).map(u -> u.getFullName()).orElse("Technician");
    }

    private static String text(Map<String, Object> body, String key) {
        Object v = body.get(key);
        if (v == null) return null;
        String s = v.toString().trim();
        return s.isEmpty() ? null : s;
    }

    private static Long number(Object v) {
        if (v == null) return null;
        if (v instanceof Number n) return n.longValue();
        try {
            return Long.valueOf(v.toString().trim());
        } catch (NumberFormatException e) {
            throw bad("technician_id must be a number.");
        }
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
