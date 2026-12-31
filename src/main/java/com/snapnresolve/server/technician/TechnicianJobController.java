package com.snapnresolve.server.technician;

import java.util.List;
import java.util.Map;

import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.snapnresolve.server.common.Viewer;
import com.snapnresolve.server.complaint.ComplaintResponse;
import com.snapnresolve.server.complaint.WorkflowService;

/**
 * Technician only (see SecurityConfig):
 *   GET  /api/technician/complaints              my jobs
 *   POST /api/technician/complaints/{id}/start   Assigned -> In Progress
 *   POST /api/technician/complaints/{id}/finish  send the proof photo -> Under Review
 *        JSON:      { "proof_photo_url": "https://res.cloudinary.com/...", "note": "Replaced the switch" }
 *        form-data: photo = the image file, note = text
 */
@RestController
@RequestMapping("/api/technician/complaints")
public class TechnicianJobController {

    private final WorkflowService workflow;

    public TechnicianJobController(WorkflowService workflow) {
        this.workflow = workflow;
    }

    @GetMapping
    public List<ComplaintResponse> myJobs(@AuthenticationPrincipal Jwt jwt) {
        return workflow.myJobs(Viewer.of(jwt));
    }

    @PostMapping("/{id}/start")
    public ComplaintResponse start(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return workflow.start(id, Viewer.of(jwt));
    }

    @PostMapping(value = "/{id}/finish", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ComplaintResponse finish(@PathVariable Long id, @RequestBody Map<String, Object> body,
                                    @AuthenticationPrincipal Jwt jwt) {
        Object url = body.get("proof_photo_url");
        Object note = body.get("note");
        return workflow.finish(id, url == null ? null : url.toString(), note == null ? null : note.toString(),
                null, Viewer.of(jwt));
    }

    @PostMapping(value = "/{id}/finish", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ComplaintResponse finishWithPhoto(@PathVariable Long id,
                                             @RequestParam(required = false) MultipartFile photo,
                                             @RequestParam(required = false) String note,
                                             @AuthenticationPrincipal Jwt jwt) {
        return workflow.finish(id, null, note, photo, Viewer.of(jwt));
    }
}
