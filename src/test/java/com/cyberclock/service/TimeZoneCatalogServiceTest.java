package com.cyberclock.service;

import com.cyberclock.model.ZoneCatalog;
import com.cyberclock.model.ZoneDefinition;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TimeZoneCatalogServiceTest {

    @Test
    void catalogContainsTheEightRequiredZonesInDisplayOrder() {
        ZoneCatalog catalog = new TimeZoneCatalogService().catalog();

        assertEquals("UTC", catalog.reference());
        assertEquals(1, catalog.updateIntervalSeconds());
        assertEquals(8, catalog.count());
        assertEquals(8, catalog.zones().size());
        assertEquals(
                List.of("Yangon", "Singapore", "Bangkok", "Tokyo", "Dubai", "London", "New York", "Sydney"),
                catalog.zones().stream().map(ZoneDefinition::city).toList());
        assertTrue(catalog.zones().stream().allMatch(zone -> zone.zoneId().contains("/")));
        assertTrue(catalog.localDetection().contains("resolvedOptions"));
        assertTrue(catalog.daylightSaving().contains("Intl"));
    }

    @Test
    void daylightSavingAbbreviationsAreConfiguredForDstZones() {
        ZoneCatalog catalog = new TimeZoneCatalogService().catalog();

        assertAbbreviations(catalog, "Europe/London", "GMT", "BST");
        assertAbbreviations(catalog, "America/New_York", "EST", "EDT");
        assertAbbreviations(catalog, "Australia/Sydney", "AEST", "AEDT");
        assertAbbreviations(catalog, "Asia/Yangon", "MMT", "MMT");
        assertAbbreviations(catalog, "Asia/Singapore", "SGT", "SGT");
        assertAbbreviations(catalog, "Asia/Bangkok", "ICT", "ICT");
        assertAbbreviations(catalog, "Asia/Tokyo", "JST", "JST");
        assertAbbreviations(catalog, "Asia/Dubai", "GST", "GST");
    }

    private static void assertAbbreviations(ZoneCatalog catalog, String zoneId, String standard, String daylight) {
        ZoneDefinition zone = catalog.zones().stream()
                .filter(item -> item.zoneId().equals(zoneId))
                .findFirst()
                .orElseThrow();
        assertEquals(standard, zone.standardAbbreviation());
        assertEquals(daylight, zone.daylightAbbreviation());
    }
}
