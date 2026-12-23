package com.cyberclock.model;

/** Server/JVM uptime and application uptime, measured independently. */
public record UptimeInfo(
        long serverUptimeSeconds,
        String serverStartedAt,
        long applicationUptimeSeconds,
        String applicationStartedAt
) {
}
