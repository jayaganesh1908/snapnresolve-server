package com.snapnresolve.server.photo;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.cloudinary.Cloudinary;
import com.cloudinary.Transformation;
import com.cloudinary.utils.ObjectUtils;

/**
 * Saves photos on Cloudinary and gives back their web address (URL).
 * We store that URL in the database (complaints.photo_url or complaints.proof_photo_url),
 * not the photo itself.
 */
@Service
public class PhotoService {

    private static final Logger log = LoggerFactory.getLogger(PhotoService.class);

    /** biggest photo we accept: 10 MB (phone camera photos are usually 2 to 5 MB) */
    public static final long MAX_BYTES = 10L * 1024 * 1024;

    /** what the photo is for; each kind goes into its own Cloudinary folder */
    public static final String KIND_COMPLAINT = "complaint";   // photo of the problem
    public static final String KIND_PROOF = "proof";           // technician's "work done" photo
    private static final Set<String> KINDS = Set.of(KIND_COMPLAINT, KIND_PROOF);

    private final Cloudinary cloudinary;   // null when the key is missing or wrong
    private final String setupProblem;     // why uploads are switched off (null = all good)

    // the keys come from .env (see application.properties). Either:
    //   SNR_CLOUDINARY_CLOUD_NAME + SNR_CLOUDINARY_API_KEY + SNR_CLOUDINARY_API_SECRET   (3 simple lines)
    //   or one line SNR_CLOUDINARY_URL=cloudinary://<api_key>:<api_secret>@<cloud_name>
    public PhotoService(@Value("${snr.cloudinary.url:}") String cloudinaryUrl,
                        @Value("${snr.cloudinary.cloud-name:}") String cloudName,
                        @Value("${snr.cloudinary.api-key:}") String apiKey,
                        @Value("${snr.cloudinary.api-secret:}") String apiSecret) {
        String url = clean(cloudinaryUrl);
        String name = clean(cloudName);
        String key = clean(apiKey);
        String secret = clean(apiSecret);
        Cloudinary client = null;
        String problem = null;

        try {
            if (!url.isEmpty()) {
                if (url.startsWith("cloudinary://")) {
                    client = new Cloudinary(url);
                } else {
                    problem = "Photo upload is not set up: SNR_CLOUDINARY_URL in .env must start with cloudinary://";
                }
            } else if (!name.isEmpty() && !key.isEmpty() && !secret.isEmpty()) {
                client = new Cloudinary(ObjectUtils.asMap(
                        "cloud_name", name,
                        "api_key", key,
                        "api_secret", secret));
            } else {
                List<String> empty = new ArrayList<>();
                if (name.isEmpty()) empty.add("SNR_CLOUDINARY_CLOUD_NAME");
                if (key.isEmpty()) empty.add("SNR_CLOUDINARY_API_KEY");
                if (secret.isEmpty()) empty.add("SNR_CLOUDINARY_API_SECRET");
                problem = "Photo upload is not set up yet: " + String.join(", ", empty) + " is empty in .env.";
            }
            if (client != null) {
                client.config.secure = true;   // always give https:// links
                if (client.config.cloudName == null || client.config.apiKey == null
                        || client.config.apiSecret == null) {
                    problem = "Photo upload is not set up: the Cloudinary settings in .env look incomplete.";
                    client = null;
                }
            }
        } catch (RuntimeException e) {
            problem = "Photo upload is not set up: the Cloudinary settings in .env are not in the right format.";
            client = null;
        }

        this.cloudinary = client;
        this.setupProblem = problem;
        if (problem != null) {
            log.warn(problem);
        } else {
            log.info("Cloudinary is ready (cloud name: {})", client.config.cloudName);
        }
    }

    /** Checks the file, sends it to Cloudinary and returns its web address. */
    public PhotoResponse upload(MultipartFile file, String kind) {
        if (cloudinary == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, setupProblem);
        }
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please choose a photo to upload.");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new ResponseStatusException(HttpStatusCode.valueOf(413), "The photo is too big. The limit is 10 MB.");
        }
        String type = file.getContentType();
        if (type == null || !type.toLowerCase(Locale.ROOT).startsWith("image/")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only photos can be uploaded (JPG, PNG or WEBP).");
        }
        if (!KINDS.contains(kind)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "kind must be 'complaint' or 'proof'.");
        }

        try {
            Map<?, ?> result = cloudinary.uploader().upload(file.getBytes(), ObjectUtils.asMap(
                    "folder", "snapnresolve/" + kind,
                    "resource_type", "image",
                    // keep at most 1600 px on the longest side: saves space, still sharp on a phone
                    "transformation", new Transformation().width(1600).height(1600).crop("limit")));
            return new PhotoResponse((String) result.get("secure_url"), (String) result.get("public_id"));
        } catch (IOException e) {
            log.error("Could not send the photo to Cloudinary", e);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Could not save the photo. Please try again.");
        } catch (RuntimeException e) {
            // Cloudinary said no (not a real image, wrong key...). Details go to the log, not to the app.
            String reason = e.getMessage() == null ? "" : e.getMessage();
            log.error("Cloudinary refused the photo: {}", reason);
            if (reason.toLowerCase(Locale.ROOT).contains("invalid image")) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This file is not a valid photo.");
            }
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Could not save the photo. Please try again.");
        }
    }

    // accepts the value even if the whole line "CLOUDINARY_URL=cloudinary://..." or quotes were pasted
    private static String clean(String value) {
        String v = value == null ? "" : value.trim();
        if (v.startsWith("CLOUDINARY_URL=")) {
            v = v.substring("CLOUDINARY_URL=".length()).trim();
        }
        if (v.length() >= 2 && (v.startsWith("\"") && v.endsWith("\"") || v.startsWith("'") && v.endsWith("'"))) {
            v = v.substring(1, v.length() - 1).trim();
        }
        return v;
    }
}
