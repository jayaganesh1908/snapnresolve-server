package com.snapnresolve.server.technician;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import jakarta.validation.Valid;

/**
 * Admin only (see SecurityConfig):
 *   GET   /api/technicians                the list, with how many open jobs each has
 *   GET   /api/admin/technicians          (same list)
 *   POST  /api/admin/technicians          add one: { name, email, password, department, phone }
 *   PATCH /api/admin/technicians/{id}     switch on/off: { "is_active": false }
 */
@RestController
public class TechnicianAdminController {

    private final TechnicianService service;

    public TechnicianAdminController(TechnicianService service) {
        this.service = service;
    }

    @GetMapping({"/api/technicians", "/api/admin/technicians"})
    public List<TechnicianResponse> list() {
        return service.list();
    }

    @PostMapping("/api/admin/technicians")
    @ResponseStatus(HttpStatus.CREATED)
    public TechnicianResponse add(@Valid @RequestBody AddTechnicianRequest request) {
        return service.add(request);
    }

    @PatchMapping("/api/admin/technicians/{id}")
    public TechnicianResponse setActive(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        if (!(body.get("is_active") instanceof Boolean active)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Send { \"is_active\": true } or false.");
        }
        return service.setActive(id, active);
    }
}
