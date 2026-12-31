package com.snapnresolve.server.complaint;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** POST /api/complaints/analyze body (matches AnalyzeComplaintInput in src/types.ts). */
public record AnalyzeRequest(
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
        Double longitude) {
}
