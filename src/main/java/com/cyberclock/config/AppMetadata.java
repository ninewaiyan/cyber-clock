package com.cyberclock.config;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * Centralised, immutable build metadata for CyberClock.
 *
 * <p>Values are filtered by Maven from {@code pom.xml} into
 * {@code /cyberclock.properties} inside the WAR. The version, build number
 * and build timestamp therefore have exactly one source of truth.</p>
 */
public final class AppMetadata {

    private static final String RESOURCE = "/cyberclock.properties";
    private static final AppMetadata INSTANCE = load();

    private final String name;
    private final String displayName;
    private final String groupId;
    private final String artifactId;
    private final String version;
    private final String displayVersion;
    private final String buildNumber;
    private final String buildTimestamp;
    private final String description;
    private final String packaging;
    private final String javaTarget;
    private final String jakartaEe;
    private final String servletVersion;

    private AppMetadata(Properties properties) {
        this.name = value(properties, "app.name", "CyberClock");
        this.displayName = value(properties, "app.displayName", "CYBERCLOCK");
        this.groupId = value(properties, "app.groupId", "com.cyberclock");
        this.artifactId = value(properties, "app.artifactId", "cyberclock");
        this.version = value(properties, "app.version", "0.0.0-dev");
        this.displayVersion = value(properties, "app.displayVersion", displayName + " v" + version);
        this.buildNumber = value(properties, "app.buildNumber", "0");
        this.buildTimestamp = value(properties, "app.buildTimestamp", "unknown");
        this.description = value(properties, "app.description", "CyberClock observability console.");
        this.packaging = value(properties, "app.packaging", "war");
        this.javaTarget = value(properties, "app.javaTarget", "17");
        this.jakartaEe = value(properties, "app.jakartaEe", "9.1+");
        this.servletVersion = value(properties, "app.servletVersion", "5.0");
    }

    public static AppMetadata get() {
        return INSTANCE;
    }

    static AppMetadata fromProperties(Properties properties) {
        return new AppMetadata(properties);
    }

    private static AppMetadata load() {
        Properties properties = new Properties();
        try (InputStream stream = AppMetadata.class.getResourceAsStream(RESOURCE)) {
            if (stream != null) {
                properties.load(stream);
            }
        } catch (IOException ignored) {
            // Safe defaults keep the diagnostic endpoints alive.
        }
        return new AppMetadata(properties);
    }

    private static String value(Properties properties, String key, String fallback) {
        String value = properties.getProperty(key);
        return value == null || value.isBlank() ? fallback : value.trim();
    }

    public String name() {
        return name;
    }

    public String displayName() {
        return displayName;
    }

    public String groupId() {
        return groupId;
    }

    public String artifactId() {
        return artifactId;
    }

    public String version() {
        return version;
    }

    public String displayVersion() {
        return displayVersion;
    }

    public String buildNumber() {
        return buildNumber;
    }

    public String buildTimestamp() {
        return buildTimestamp;
    }

    public String description() {
        return description;
    }

    public String packaging() {
        return packaging;
    }

    public String artifact() {
        return artifactId + "." + packaging;
    }

    public String javaTarget() {
        return javaTarget;
    }

    public String jakartaEe() {
        return jakartaEe;
    }

    public String servletVersion() {
        return servletVersion;
    }
}
