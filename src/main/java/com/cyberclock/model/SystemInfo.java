package com.cyberclock.model;

/** Complete response model for {@code GET /api/info}. */
public record SystemInfo(
        String status,
        boolean available,
        String timestamp,
        ApplicationInfo application,
        DeploymentInfo deployment,
        RuntimeInfo runtime,
        OperatingSystemInfo operatingSystem,
        HostInfo host,
        MemoryInfo memory,
        UptimeInfo uptime
) {
}
