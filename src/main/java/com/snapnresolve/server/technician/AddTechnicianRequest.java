package com.snapnresolve.server.technician;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * POST /api/admin/technicians: the admin adds a technician.
 * Technicians use the app themselves, so they get a login (email + password).
 * The admin gives the technician this first password.
 */
public record AddTechnicianRequest(
        @NotBlank(message = "Please enter the technician name.")
        @Size(min = 2, max = 100, message = "Please enter the technician name.")
        String name,

        @NotBlank(message = "Please enter the technician's email.")
        @Email(message = "Please enter a valid email address.")
        String email,

        @NotBlank(message = "Please set a password for the technician.")
        @Size(min = 8, max = 72, message = "Password must be at least 8 characters long.")
        String password,

        @NotBlank(message = "Please choose a department.")
        String department,

        @Pattern(regexp = "^$|^[0-9+\\-\\s]{7,15}$", message = "Please enter a valid phone number.")
        String phone) {
}
