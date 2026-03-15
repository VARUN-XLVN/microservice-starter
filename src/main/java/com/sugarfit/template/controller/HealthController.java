package com.sugarfit.template.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Simple liveness endpoint separate from /actuator/health.
 * Used by load-balancers and container probes — no auth required.
 */
@RestController
@RequestMapping("/health")
@Tag(name = "Health", description = "Service liveness probe")
public class HealthController {

    @GetMapping
    @Operation(summary = "Liveness probe", description = "Returns UP when the service is healthy")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of("status", "UP"));
    }
}
