package com.cyberclock.model;

import java.util.List;

/** Supported timezone set and the client-side rules used to render it. */
public record ZoneCatalog(
        String reference,
        int updateIntervalSeconds,
        String localDetection,
        String daylightSaving,
        int count,
        List<ZoneDefinition> zones
) {
}
