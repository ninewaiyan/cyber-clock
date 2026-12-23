package com.cyberclock.model;

/** Declarative definition of one world clock shown in the dashboard. */
public record ZoneDefinition(
        String zoneId,
        String city,
        String country,
        String code,
        String region,
        String standardAbbreviation,
        String daylightAbbreviation
) {
}
