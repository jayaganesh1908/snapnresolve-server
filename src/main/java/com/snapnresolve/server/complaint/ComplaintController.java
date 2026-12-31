package com.snapnresolve.server.complaint;

import java.util.List;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.snapnresolve.server.common.Viewer;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Valid;
import jakarta.validation.Validator;

/**
 * The complaint links (all need a login token):
 *
 *   POST /api/complaints/analyze      AI check before saving (department, urgency, duplicate)
 *   POST /api/complaints              report a problem (JSON with photo_url, or form-data with the photo file)
 *   GET  /api/complaints              all complaints, with filters: status, category, urgency,
 *                                     building, search, sort (priority|upvotes|newest), open_only
 *   GET  /api/complaints/mine         the ones I reported
 *   GET  /api/complaints/{id}         one complaint + its history
 *   POST /api/complaints/{id}/upvote  upvote / remove my upvote
 */
@RestController
@RequestMapping("/api/complaints")
public class ComplaintController {

    private final ComplaintService service;
    private final Validator validator;

    public ComplaintController(ComplaintService service, Validator validator) {
        this.service = service;
        this.validator = validator;
    }

    @PostMapping("/analyze")
    public AnalysisResponse analyze(@Valid @RequestBody AnalyzeRequest request, @AuthenticationPrincipal Jwt jwt) {
        return service.analyze(request, Viewer.of(jwt));
    }

    // JSON: { "description": "...", "building": "...", "spot": "...", "photo_url": "...", "force": false }
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ComplaintResponse create(@Valid @RequestBody CreateComplaintRequest request,
                                    @AuthenticationPrincipal Jwt jwt) {
        return service.create(request, null, Viewer.of(jwt));
    }

    // form-data: the same fields as text, plus "photo" = the image file
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ComplaintResponse createWithPhoto(@RequestParam(required = false) String description,
                                             @RequestParam(required = false) String building,
                                             @RequestParam(required = false) String spot,
                                             @RequestParam(required = false) Double latitude,
                                             @RequestParam(required = false) Double longitude,
                                             @RequestParam(required = false) Boolean force,
                                             @RequestParam(required = false) MultipartFile photo,
                                             @AuthenticationPrincipal Jwt jwt) {
        CreateComplaintRequest request =
                new CreateComplaintRequest(description, building, spot, latitude, longitude, null, force);
        Set<ConstraintViolation<CreateComplaintRequest>> problems = validator.validate(request);
        if (!problems.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, problems.iterator().next().getMessage());
        }
        return service.create(request, photo, Viewer.of(jwt));
    }

    @GetMapping
    public List<ComplaintResponse> list(@RequestParam(required = false) String status,
                                        @RequestParam(required = false) String category,
                                        @RequestParam(required = false) String urgency,
                                        @RequestParam(required = false) String building,
                                        @RequestParam(required = false) String search,
                                        @RequestParam(required = false, defaultValue = "priority") String sort,
                                        @RequestParam(name = "open_only", required = false, defaultValue = "false")
                                        boolean openOnly,
                                        @AuthenticationPrincipal Jwt jwt) {
        return service.list(new ComplaintFilter(status, category, urgency, building, search, sort, openOnly),
                Viewer.of(jwt));
    }

    @GetMapping("/mine")
    public List<ComplaintResponse> mine(@AuthenticationPrincipal Jwt jwt) {
        return service.mine(Viewer.of(jwt));
    }

    @GetMapping("/{id}")
    public ComplaintDetailResponse get(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return service.get(id, Viewer.of(jwt));
    }

    @PostMapping("/{id}/upvote")
    public UpvoteResponse upvote(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return service.toggleUpvote(id, Viewer.of(jwt));
    }
}
