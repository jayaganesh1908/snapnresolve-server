package com.snapnresolve.server.complaint;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.snapnresolve.server.ai.Analysis;
import com.snapnresolve.server.ai.AnalysisService;
import com.snapnresolve.server.common.Viewer;
import com.snapnresolve.server.photo.PhotoService;

/**
 * Everything students do with complaints: check with the AI, report, list, open, upvote.
 */
@Service
public class ComplaintService {

    private final ComplaintRepository complaints;
    private final StatusHistoryRepository history;
    private final AnalysisService analysisService;
    private final PhotoService photoService;
    private final ComplaintMapper mapper;

    public ComplaintService(ComplaintRepository complaints, StatusHistoryRepository history,
                            AnalysisService analysisService, PhotoService photoService, ComplaintMapper mapper) {
        this.complaints = complaints;
        this.history = history;
        this.analysisService = analysisService;
        this.photoService = photoService;
        this.mapper = mapper;
    }

    /** POST /api/complaints/analyze: what the AI thinks, without saving anything */
    public AnalysisResponse analyze(AnalyzeRequest req, Viewer viewer) {
        Analysis a = analysisService.analyze(req.description().trim(), req.building(), req.spot());
        ComplaintResponse duplicate = a.duplicateId() == null ? null
                : complaints.findById(a.duplicateId()).map(c -> mapper.toResponse(c, viewer)).orElse(null);
        return new AnalysisResponse(a.category(), round2(a.categoryConfidence()), a.urgency(), a.urgencyScore(),
                a.reasons(), a.aiSource(), duplicate, duplicate == null ? null : a.similarity());
    }

    /** POST /api/complaints: save a new complaint (photo = a file sent as form-data, or null) */
    @Transactional
    public ComplaintResponse create(CreateComplaintRequest req, MultipartFile photo, Viewer viewer) {
        String description = req.description().trim();
        String building = req.building().trim();
        String spot = blankToNull(req.spot());

        Analysis a = analysisService.analyze(description, building, spot);
        if (a.duplicateId() != null && !req.isForced()) {
            throw new DuplicateComplaintException(a.duplicateId(), a.similarity());
        }

        // a photo file sent with the complaint goes to Cloudinary now (after the duplicate check)
        String photoUrl = req.photoUrl();
        if (photo != null && !photo.isEmpty()) {
            photoUrl = photoService.upload(photo, PhotoService.KIND_COMPLAINT).url();
        }

        Complaint c = new Complaint(viewer.id(), description, building, spot,
                req.latitude(), req.longitude(), photoUrl);
        c.setCategory(a.category());
        c.setCategoryConfidence(a.categoryConfidence());
        c.setUrgency(a.urgency());
        c.setUrgencyScore(a.urgencyScore());
        c.setAiReasons(a.reasons());
        c.setAiSource(a.aiSource());
        c.setDuplicateOf(a.duplicateId());
        complaints.save(c);

        String note = a.duplicateId() == null ? "Complaint submitted."
                : "Submitted by the student after seeing a similar complaint (#" + a.duplicateId() + ").";
        history.save(new StatusHistory(c.getId(), Complaint.REPORTED, note, viewer.id()));
        return mapper.toResponse(c, viewer);
    }

    /** GET /api/complaints: everyone's complaints, with filters and sorting (like the app's filter bar) */
    public List<ComplaintResponse> list(ComplaintFilter f, Viewer viewer) {
        Stream<Complaint> s = complaints.findAll().stream();
        if (f.openOnly()) s = s.filter(c -> !c.isResolved());
        if (notBlank(f.status())) s = s.filter(c -> c.getStatus().equals(f.status()));
        if (notBlank(f.category())) s = s.filter(c -> c.getCategory().equals(f.category()));
        if (notBlank(f.urgency())) s = s.filter(c -> c.getUrgency().equals(f.urgency()));
        if (notBlank(f.building())) s = s.filter(c -> c.getBuilding().equalsIgnoreCase(f.building().trim()));

        List<Complaint> list = s.sorted(comparator(f.sort())).toList();
        List<ComplaintResponse> out = mapper.toResponses(list, viewer);

        if (notBlank(f.search())) {
            String q = f.search().trim().toLowerCase(Locale.ROOT);
            out = out.stream().filter(r -> matches(r, q)).toList();
        }
        return out;
    }

    /** GET /api/complaints/mine: the complaints this user reported, newest first */
    public List<ComplaintResponse> mine(Viewer viewer) {
        return mapper.toResponses(complaints.findByReporterIdOrderByCreatedAtDesc(viewer.id()), viewer);
    }

    /** GET /api/complaints/{id}: one complaint with its tracker history */
    public ComplaintDetailResponse get(Long id, Viewer viewer) {
        Complaint c = find(id);
        List<StatusHistory> steps = history.findByComplaintIdOrderByCreatedAtAscIdAsc(id);
        Map<Long, String> names = mapper.userNames(steps.stream().map(StatusHistory::getChangedBy).toList());
        boolean canSeeReporter = viewer.isAdmin() || Objects.equals(viewer.id(), c.getReporterId());

        List<HistoryResponse> items = steps.stream().map(h -> {
            String name = names.get(h.getChangedBy());
            // other students do not see who reported the problem
            if (!canSeeReporter && Objects.equals(h.getChangedBy(), c.getReporterId())) {
                name = "Campus Student";
            }
            return new HistoryResponse(h.getId(), h.getStatus(), h.getNote(), name, h.getCreatedAt());
        }).toList();
        return new ComplaintDetailResponse(mapper.toResponse(c, viewer), items);
    }

    /** POST /api/complaints/{id}/upvote: upvote, or take the upvote back if already given */
    @Transactional
    public UpvoteResponse toggleUpvote(Long id, Viewer viewer) {
        Complaint c = find(id);
        if (Objects.equals(c.getReporterId(), viewer.id())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot upvote your own complaint.");
        }
        boolean upvoted;
        if (complaints.countUpvote(id, viewer.id()) > 0) {
            complaints.removeUpvote(id, viewer.id());
            upvoted = false;
        } else {
            complaints.addUpvote(id, viewer.id());
            upvoted = true;
        }
        complaints.refreshUpvoteCount(id);
        int count = find(id).getUpvoteCount();
        return new UpvoteResponse(upvoted, count);
    }

    // ------------------------------------------------------------------ helpers

    public Complaint find(Long id) {
        return complaints.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Complaint not found."));
    }

    private static Comparator<Complaint> comparator(String sort) {
        Comparator<Complaint> newest = Comparator.comparing(Complaint::getCreatedAt).reversed();
        Comparator<Complaint> byPriority = Comparator.comparingInt(Complaint::priority).reversed();
        if ("newest".equals(sort)) {
            return newest;
        }
        if ("upvotes".equals(sort)) {
            return Comparator.comparing(Complaint::getUpvoteCount, Comparator.reverseOrder()).thenComparing(byPriority);
        }
        return byPriority.thenComparing(newest);   // default: priority
    }

    // search box: matches the code (snr-0007), description, building, spot, department or technician
    private static boolean matches(ComplaintResponse r, String q) {
        String code = String.format("snr-%04d", r.id());
        return code.contains(q)
                || r.description().toLowerCase(Locale.ROOT).contains(q)
                || r.building().toLowerCase(Locale.ROOT).contains(q)
                || (r.spot() != null && r.spot().toLowerCase(Locale.ROOT).contains(q))
                || r.category().toLowerCase(Locale.ROOT).contains(q)
                || (r.technicianName() != null && r.technicianName().toLowerCase(Locale.ROOT).contains(q));
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static double round2(double v) {
        return Math.round(v * 100) / 100.0;
    }
}
