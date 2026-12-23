package com.cyberclock.model;

/** Response model for {@code GET /api/health}. */
public record HealthStatus(
        String status,
        boolean available,
        String service,
        String version,
        String buildNumber,
        String timestamp,
        long uptimeSeconds
) {
}
