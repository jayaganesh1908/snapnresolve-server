package com.snapnresolve.server;

import java.util.Map;

import jakarta.persistence.EntityManager;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {

    private final EntityManager db;

    public HealthController(EntityManager db) {
        this.db = db;
    }

    // Open http://localhost:8080/api/health to check the server and the database
    @GetMapping("/api/health")
    public Map<String, Object> health() {
        Number users = (Number) db.createNativeQuery("select count(*) from users").getSingleResult();
        return Map.of(
                "status", "ok",
                "database", "connected",
                "users", users.intValue()
        );
    }
}