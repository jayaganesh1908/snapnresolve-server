package com.snapnresolve.server.photo;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * What the server sends back after a photo is saved:
 * { "url": "https://res.cloudinary.com/...", "public_id": "snapnresolve/complaint/abc123" }
 *
 * url       = the web address of the photo; the app shows it and we store it in the database
 * public_id = Cloudinary's own name for the photo (needed only if we ever delete it)
 */
public record PhotoResponse(
        String url,
        @JsonProperty("public_id") String publicId) {
}
