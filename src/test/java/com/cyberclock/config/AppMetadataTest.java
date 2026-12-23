package com.cyberclock.config;

import org.junit.jupiter.api.Test;

import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AppMetadataTest {

    @Test
    void bundledBuildMetadataIsFilteredByMaven() {
        AppMetadata metadata = AppMetadata.get();

        assertEquals("CyberClock", metadata.name());
        assertEquals("CYBERCLOCK", metadata.displayName());
        assertEquals("com.cyberclock", metadata.groupId());
        assertEquals("cyberclock", metadata.artifactId());
        assertEquals("1.0.0", metadata.version());
        assertEquals("CYBERCLOCK v1.0.0", metadata.displayVersion());
        assertEquals("1", metadata.buildNumber());
        assertEquals("cyberclock.war", metadata.artifact());
        assertEquals("war", metadata.packaging());
        assertEquals("17", metadata.javaTarget());
        assertEquals("9.1+", metadata.jakartaEe());
        assertEquals("5.0", metadata.servletVersion());
        assertFalse(metadata.description().contains("JBoss"), "description should stay vendor-neutral");
        assertTrue(metadata.buildTimestamp().matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}Z"),
                "build timestamp should be an ISO-8601 UTC instant, was: " + metadata.buildTimestamp());
        assertFalse(metadata.description().isBlank());
        assertFalse(metadata.description().contains("${"));
    }

    @Test
    void emptyPropertiesFallBackToSafeDefaults() {
        AppMetadata metadata = AppMetadata.fromProperties(new Properties());

        assertEquals("CyberClock", metadata.name());
        assertEquals("0.0.0-dev", metadata.version());
        assertEquals("cyberclock.war", metadata.artifact());
        assertEquals("war", metadata.packaging());
    }

    @Test
    void blankValuesUseFallbacks() {
        Properties properties = new Properties();
        properties.setProperty("app.name", "CustomClock");
        properties.setProperty("app.version", "   ");

        AppMetadata metadata = AppMetadata.fromProperties(properties);

        assertEquals("CustomClock", metadata.name());
        assertEquals("0.0.0-dev", metadata.version());
        assertEquals("CYBERCLOCK v0.0.0-dev", metadata.displayVersion());
    }
}
