package com.snapnresolve.server.admin;

import java.util.Map;

import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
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
 * Admin only (see SecurityConfig):
 *   PATCH /api/admin/complaints/{id}           { status?, technician_id?, category?, admin_note? }
 *   POST  /api/admin/complaints/{id}/approve   { note? }   Under Review -> Resolved
 *   POST  /api/admin/complaints/{id}/reject    { note }    Under Review -> In Progress
 *   POST  /api/admin/complaints/{id}/proof     form-data "photo" (admin uploads a proof photo)
 *   GET   /api/admin/analytics                 numbers for the charts
 */
@RestController
@RequestMapping("/api/admin")
public class AdminComplaintController {

    private final WorkflowService workflow;
    private final AnalyticsService analytics;

    public AdminComplaintController(WorkflowService workflow, AnalyticsService analytics) {
        this.workflow = workflow;
        this.analytics = analytics;
    }

    @PatchMapping("/complaints/{id}")
    public ComplaintResponse update(@PathVariable Long id, @RequestBody Map<String, Object> body,
                                    @AuthenticationPrincipal Jwt jwt) {
        return workflow.adminUpdate(id, body, Viewer.of(jwt));
    }

    @PostMapping("/complaints/{id}/approve")
    public ComplaintResponse approve(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> body,
                                     @AuthenticationPrincipal Jwt jwt) {
        return workflow.approve(id, note(body), Viewer.of(jwt));
    }

    @PostMapping("/complaints/{id}/reject")
    public ComplaintResponse reject(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> body,
                                    @AuthenticationPrincipal Jwt jwt) {
        return workflow.reject(id, note(body), Viewer.of(jwt));
    }

    @PostMapping(value = "/complaints/{id}/proof", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ComplaintResponse proof(@PathVariable Long id, @RequestParam("photo") MultipartFile photo,
                                   @AuthenticationPrincipal Jwt jwt) {
        return workflow.adminProof(id, photo, Viewer.of(jwt));
    }

    @GetMapping("/analytics")
    public AnalyticsResponse analytics() {
        return analytics.build();
    }

    private static String note(Map<String, Object> body) {
        return body == null || body.get("note") == null ? null : body.get("note").toString();
    }
}
