package com.cyberclock.model;

/** Operating-system facts sourced from the JVM platform MXBean. */
public record OperatingSystemInfo(
        String name,
        String version,
        String architecture,
        int availableProcessors,
        double systemLoadAverage
) {
}
