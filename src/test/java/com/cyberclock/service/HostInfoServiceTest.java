package com.cyberclock.service;

import com.cyberclock.model.DiskSpaceInfo;
import com.cyberclock.model.HostInfo;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HostInfoServiceTest {

    @Test
    void collectsPhysicalMemoryCpuAndMountedDisks() {
        HostInfo host = new HostInfoService().collect();

        assertNotNull(host.disks());
        assertFalse(host.disks().isEmpty(), "at least one mounted filesystem should be reported");
        assertTrue(host.physicalMemoryTotalBytes() > 0, "HotSpot should expose total physical memory");
        assertTrue(host.physicalMemoryFreeBytes() >= 0);
        assertTrue(host.physicalMemoryUsedBytes() >= 0);
        assertTrue(host.physicalMemoryUsagePercent() >= 0.0 && host.physicalMemoryUsagePercent() <= 100.0);
        assertTrue(host.swapUsagePercent() <= 100.0);

        for (DiskSpaceInfo disk : host.disks()) {
            assertNotNull(disk.mountPoint());
            assertFalse(disk.mountPoint().isBlank());
            assertFalse(disk.fileSystem().isBlank());
            assertNotNull(disk.source());
            assertNotNull(disk.storageType());
            assertTrue(java.util.Set.of("physical", "virtual", "network", "host", "local")
                    .contains(disk.storageType()), "unexpected storage type: " + disk.storageType());
            assertNotNull(disk.model());
            assertTrue(disk.totalBytes() > 0);
            assertTrue(disk.usedBytes() >= 0);
            assertTrue(disk.usableBytes() >= 0);
            assertTrue(disk.usagePercent() >= 0.0 && disk.usagePercent() <= 100.0);
            assertEquals(disk.totalBytes() - disk.freeBytes(), disk.usedBytes());
        }
    }

    @Test
    void rootFilesystemIsListedFirstWhenPresent() {
        HostInfo host = new HostInfoService().collect();

        boolean hasRoot = host.disks().stream().anyMatch(disk -> "/".equals(disk.mountPoint()));
        if (hasRoot) {
            assertEquals("/", host.disks().get(0).mountPoint());
        }
    }
}
