package com.snapnresolve.server.technician;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.snapnresolve.server.complaint.Complaint;
import com.snapnresolve.server.complaint.ComplaintRepository;
import com.snapnresolve.server.user.User;
import com.snapnresolve.server.user.UserRepository;

/** The admin's technician list: see all, add one, switch one on or off. */
@Service
public class TechnicianService {

    private final TechnicianRepository technicians;
    private final UserRepository users;
    private final ComplaintRepository complaints;
    private final PasswordEncoder passwordEncoder;

    public TechnicianService(TechnicianRepository technicians, UserRepository users,
                             ComplaintRepository complaints, PasswordEncoder passwordEncoder) {
        this.technicians = technicians;
        this.users = users;
        this.complaints = complaints;
        this.passwordEncoder = passwordEncoder;
    }

    public List<TechnicianResponse> list() {
        List<Technician> all = technicians.findAllByOrderByIdAsc();
        Map<Long, User> byId = new java.util.HashMap<>();
        users.findAllById(all.stream().map(Technician::getUserId).toList()).forEach(u -> byId.put(u.getId(), u));
        return all.stream().map(t -> toResponse(t, byId.get(t.getUserId()))).toList();
    }

    /** makes a login (users row, role technician) and the technicians row together */
    @Transactional
    public TechnicianResponse add(AddTechnicianRequest req) {
        if (!Complaint.CATEGORIES.contains(req.department())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Department must be one of: " + String.join(", ", Complaint.CATEGORIES) + ".");
        }
        String email = req.email().trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmail(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with this email already exists.");
        }
        User user = users.save(new User(req.name().trim(), email, passwordEncoder.encode(req.password()),
                User.ROLE_TECHNICIAN));
        String phone = req.phone() == null || req.phone().isBlank() ? null : req.phone().trim();
        Technician tech = technicians.save(new Technician(user.getId(), req.department(), phone));
        return toResponse(tech, user);
    }

    @Transactional
    public TechnicianResponse setActive(Long id, boolean active) {
        Technician tech = technicians.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Technician not found."));
        tech.setActive(active);
        return toResponse(tech, users.findById(tech.getUserId()).orElse(null));
    }

    private TechnicianResponse toResponse(Technician t, User u) {
        return new TechnicianResponse(t.getId(), t.getUserId(),
                u == null ? null : u.getFullName(),
                u == null ? null : u.getEmail(),
                t.getDepartment(), t.getPhone(), t.isActive(),
                complaints.countOpenForTechnician(t.getId()));
    }
}
