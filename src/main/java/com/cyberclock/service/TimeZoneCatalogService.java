package com.cyberclock.service;

import com.cyberclock.model.ZoneCatalog;
import com.cyberclock.model.ZoneDefinition;

import java.util.List;

/** Static catalog of the time zones rendered by the SOC clock wall. */
public final class TimeZoneCatalogService {

    private static final ZoneCatalog CATALOG = buildCatalog();

    public ZoneCatalog catalog() {
        return CATALOG;
    }

    private static ZoneCatalog buildCatalog() {
        List<ZoneDefinition> zones = List.of(
                new ZoneDefinition("Asia/Yangon", "Yangon", "Myanmar", "YGN",
                        "Myanmar Time", "MMT", "MMT"),
                new ZoneDefinition("Asia/Singapore", "Singapore", "Singapore", "SIN",
                        "Singapore Time", "SGT", "SGT"),
                new ZoneDefinition("Asia/Bangkok", "Bangkok", "Thailand", "BKK",
                        "Indochina Time", "ICT", "ICT"),
                new ZoneDefinition("Asia/Tokyo", "Tokyo", "Japan", "TYO",
                        "Japan Standard Time", "JST", "JST"),
                new ZoneDefinition("Asia/Dubai", "Dubai", "United Arab Emirates", "DXB",
                        "Gulf Standard Time", "GST", "GST"),
                new ZoneDefinition("Europe/London", "London", "United Kingdom", "LON",
                        "United Kingdom Time", "GMT", "BST"),
                new ZoneDefinition("America/New_York", "New York", "United States", "NYC",
                        "Eastern Time", "EST", "EDT"),
                new ZoneDefinition("Australia/Sydney", "Sydney", "Australia", "SYD",
                        "Australian Eastern Time", "AEST", "AEDT")
        );
        return new ZoneCatalog(
                "UTC",
                1,
                "Intl.DateTimeFormat().resolvedOptions().timeZone",
                "Automatic (IANA tzdata via Intl)",
                zones.size(),
                zones
        );
    }
}
