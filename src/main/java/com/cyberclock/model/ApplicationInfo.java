package com.cyberclock.model;

/** Build identity of the deployed CyberClock application. */
public record ApplicationInfo(
        String name,
        String version,
        String displayVersion,
        String buildNumber,
        String buildTimestamp,
        String description,
        String javaTarget,
        String jakartaEe
) {
}
