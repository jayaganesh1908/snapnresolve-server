package com.snapnresolve.server.photo;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.snapnresolve.server.user.User;

/**
 * The photo upload link.
 *
 * POST /api/photos   (needs a login token)
 *   form-data:  file = the photo
 *               kind = complaint (default) or proof
 *   answer 201: { "url": "https://res.cloudinary.com/...", "public_id": "..." }
 *
 * The app uploads the photo first, then sends the url with the complaint (Step 6)
 * or with the "work done" proof (Step 9).
 */
@RestController
@RequestMapping("/api/photos")
public class PhotoController {

    private final PhotoService photoService;

    public PhotoController(PhotoService photoService) {
        this.photoService = photoService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public PhotoResponse upload(@RequestParam("file") MultipartFile file,
                                @RequestParam(name = "kind", defaultValue = PhotoService.KIND_COMPLAINT) String kind,
                                @AuthenticationPrincipal Jwt jwt) {
        // only technicians (and the admin) upload "work done" proof photos
        String role = jwt.getClaimAsString("role");
        if (PhotoService.KIND_PROOF.equals(kind)
                && !User.ROLE_TECHNICIAN.equals(role) && !User.ROLE_ADMIN.equals(role)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only technicians can upload proof photos.");
        }
        return photoService.upload(file, kind);
    }
}
