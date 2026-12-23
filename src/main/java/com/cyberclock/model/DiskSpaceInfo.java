package com.cyberclock.model;

/** Capacity and usage of one mounted filesystem. */
public record DiskSpaceInfo(
        String mountPoint,
        String fileSystem,
        long totalBytes,
        long freeBytes,
        long usableBytes,
        long usedBytes,
        double usagePercent
) {
}
