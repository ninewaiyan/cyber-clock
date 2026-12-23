package com.cyberclock.model;

import java.util.List;

/**
 * Host-level resources that sit outside the JVM heap: physical memory, swap,
 * CPU load, host uptime and mounted disk capacity. Values that a particular JVM
 * or platform cannot report use {@code -1} (or an empty disk list).
 */
public record HostInfo(
        long physicalMemoryTotalBytes,
        long physicalMemoryFreeBytes,
        long physicalMemoryUsedBytes,
        double physicalMemoryUsagePercent,
        long swapTotalBytes,
        long swapFreeBytes,
        long swapUsedBytes,
        double swapUsagePercent,
        double systemCpuLoadPercent,
        double processCpuLoadPercent,
        long processCpuTimeMillis,
        long hostUptimeSeconds,
        List<DiskSpaceInfo> disks
) {
}
