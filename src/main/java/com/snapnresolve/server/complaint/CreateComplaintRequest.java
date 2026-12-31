package com.snapnresolve.server.complaint;

import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * POST /api/complaints body (JSON).
 *   photo_url - from POST /api/photos (upload the photo first), or leave it out
 *   force     - true = save it even if the AI found a similar open complaint
 * The app can also send the same fields as form-data with the photo file itself (see ComplaintController).
 */
public record CreateComplaintRequest(
        @NotBlank(message = "Please describe the problem.")
        @Size(min = 10, max = 1000, message = "Description must be between 10 and 1000 characters.")
        String description,

        @NotBlank(message = "Please choose a building.")
        @Size(max = 100, message = "Building name is too long.")
        String building,

        @Size(max = 100, message = "Spot is too long (max 100 characters).")
        String spot,

        @DecimalMin(value = "-90", message = "Latitude is not valid.")
        @DecimalMax(value = "90", message = "Latitude is not valid.")
        Double latitude,

        @DecimalMin(value = "-180", message = "Longitude is not valid.")
        @DecimalMax(value = "180", message = "Longitude is not valid.")
        Double longitude,

        // only photos saved on Cloudinary (by POST /api/photos) are accepted
        @JsonProperty("photo_url")
        @Size(max = 500, message = "Photo link is too long.")
        @Pattern(regexp = "^https://res\\.cloudinary\\.com/.+", message = "Upload the photo with POST /api/photos first.")
        String photoUrl,

        Boolean force) {

    public boolean isForced() {
        return Boolean.TRUE.equals(force);
    }
}
