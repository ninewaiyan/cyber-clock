package com.cyberclock.model;

/**
 * Capacity and usage of one mounted filesystem.
 *
 * <p>{@code storageType} classifies the backing storage as reported by the
 * platform: {@code physical}, {@code virtual}, {@code network} (NAS/SAN
 * shares such as NFS, CIFS/SMB, SSHFS), {@code host} (WSL/VM host shares such
 * as a Windows drive) or {@code local} when the backing cannot be classified.
 * {@code source} is the device or remote export (for example {@code /dev/sda1},
 * {@code nas01:/export}, {@code //nas01/share} or {@code C:\}).</p>
 */
public record DiskSpaceInfo(
        String mountPoint,
        String fileSystem,
        String source,
        String storageType,
        String model,
        long totalBytes,
        long freeBytes,
        long usableBytes,
        long usedBytes,
        double usagePercent
) {
}
