package com.cyberclock.model;

/**
 * JVM memory statistics in bytes. A negative maximum means the pool has no
 * configured upper bound (typical for non-heap memory).
 */
public record MemoryInfo(
        long heapUsedBytes,
        long heapCommittedBytes,
        long heapMaxBytes,
        double heapUsagePercent,
        long nonHeapUsedBytes,
        long nonHeapCommittedBytes,
        long nonHeapMaxBytes,
        double nonHeapUsagePercent
) {
}
