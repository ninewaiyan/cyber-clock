package com.cyberclock.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Vendor-neutral application-server detection.
 *
 * <p>The raw value always comes from {@code ServletContext.getServerInfo()}.
 * JBoss EAP is the only vendor with an optional version file lookup
 * ({@code $JBOSS_HOME/version.txt}) so that the product can be reported as
 * "JBoss EAP 8.1" instead of the underlying WildFly Core build string. Every
 * other server is identified from its standard container info.</p>
 */
final class ServerPlatformDetector {

    record Platform(String product, String version, String vendor) {
    }

    private static final Pattern VERSION_LINE = Pattern.compile("Version\\s+([0-9][A-Za-z0-9._-]*)");
    private static final Pattern JBOSS_EAP = Pattern.compile("(?i)JBoss\\s+EAP\\s+([0-9][0-9A-Za-z._-]*)");
    private static final Pattern WILDFLY = Pattern.compile("(?i)WildFly(?:\\s+Server)?[/ ]([0-9][0-9A-Za-z._-]*)");
    private static final Pattern WEBLOGIC = Pattern.compile("(?i)WebLogic(?:\\s+Server)?\\s+([0-9][0-9A-Za-z._-]*)");
    private static final Pattern TOMCAT = Pattern.compile("(?i)Apache\\s+Tomcat[/ ]([0-9][0-9A-Za-z._-]*)");
    private static final Pattern PAYARA = Pattern.compile("(?i)Payara(?:\\s+Server)?\\s+([0-9][0-9A-Za-z._-]*)");
    private static final Pattern GLASSFISH = Pattern.compile(
            "(?i)GlassFish(?:\\s+Server)?(?:\\s+Open\\s+Source\\s+Edition)?\\s+([0-9][0-9A-Za-z._-]*)");
    private static final Pattern JETTY = Pattern.compile("(?i)Jetty[/ (]+([0-9][0-9A-Za-z._-]*)");
    private static final Pattern OPEN_LIBERTY = Pattern.compile("(?i)Open\\s+Liberty[/ ]([0-9][0-9A-Za-z._-]*)");
    private static final Pattern WEBSPHERE = Pattern.compile(
            "(?i)WebSphere(?:\\s+Application\\s+Server)?(?:\\s+Liberty)?[/ ]+([0-9][0-9A-Za-z._-]*)");
    private static final Pattern UNDERTOW = Pattern.compile("(?i)Undertow[/ ]([0-9][0-9A-Za-z._-]*)");

    private ServerPlatformDetector() {
    }

    /**
     * Resolves the product, version and vendor. Prefers {@code $JBOSS_HOME/version.txt}
     * on JBoss EAP; falls back to the servlet container's server info for all servers.
     */
    static Platform detect(String serverInfo) {
        Platform eap = detectFromVersionFile();
        return eap != null ? eap : detectFromServerInfo(serverInfo);
    }

    static Platform detectFromVersionFile() {
        String home = System.getProperty("jboss.home.dir");
        if (!hasText(home)) {
            return null;
        }
        Path versionFile = Paths.get(home, "version.txt");
        try {
            if (!Files.isRegularFile(versionFile)) {
                return null;
            }
            for (String line : Files.readAllLines(versionFile, StandardCharsets.UTF_8)) {
                Matcher matcher = VERSION_LINE.matcher(line);
                if (matcher.find()) {
                    String version = matcher.group(1);
                    return new Platform("JBoss EAP " + version, version, "Red Hat");
                }
            }
        } catch (IOException ignored) {
            // Fall through to the container-provided server info.
        }
        return null;
    }

    static Platform detectFromServerInfo(String serverInfo) {
        String raw = hasText(serverInfo) ? serverInfo.trim() : "unknown";
        String lower = raw.toLowerCase(Locale.ROOT);

        if (lower.contains("jboss") && lower.contains("eap")) {
            Platform platform = match(raw, JBOSS_EAP, "JBoss EAP ", "Red Hat");
            if (platform != null) return platform;
        }
        if (lower.contains("weblogic")) {
            Platform platform = match(raw, WEBLOGIC, "Oracle WebLogic Server ", "Oracle");
            if (platform != null) return platform;
        }
        if (lower.contains("tomcat")) {
            Platform platform = match(raw, TOMCAT, "Apache Tomcat ", "Apache Software Foundation");
            if (platform != null) return platform;
        }
        if (lower.contains("payara")) {
            Platform platform = match(raw, PAYARA, "Payara Server ", "Payara Services");
            if (platform != null) return platform;
        }
        if (lower.contains("glassfish")) {
            Platform platform = match(raw, GLASSFISH, "GlassFish ", "Eclipse Foundation");
            if (platform != null) return platform;
        }
        if (lower.contains("open liberty")) {
            Platform platform = match(raw, OPEN_LIBERTY, "Open Liberty ", "Open Liberty");
            if (platform != null) return platform;
        }
        if (lower.contains("websphere")) {
            Platform platform = match(raw, WEBSPHERE, "IBM WebSphere Application Server ", "IBM");
            if (platform != null) return platform;
        }
        if (lower.contains("jetty")) {
            Platform platform = match(raw, JETTY, "Eclipse Jetty ", "Eclipse Foundation");
            if (platform != null) return platform;
        }
        if (lower.contains("undertow")) {
            Platform platform = match(raw, UNDERTOW, "Undertow ", "Red Hat");
            if (platform != null) return platform;
        }
        if (lower.contains("wildfly")) {
            Platform platform = match(raw, WILDFLY, "WildFly ", "WildFly Community");
            if (platform != null) return platform;
        }
        return new Platform(raw, "unknown", "unknown");
    }

    /** Coarse runtime mode used by {@code deployment.serverMode}. */
    static String modeFromServerInfo(String serverInfo) {
        String lower = serverInfo == null ? "" : serverInfo.toLowerCase(Locale.ROOT);
        if (lower.contains("jboss") || lower.contains("wildfly")) return "wildfly";
        if (lower.contains("weblogic")) return "weblogic";
        if (lower.contains("tomcat")) return "tomcat";
        if (lower.contains("payara") || lower.contains("glassfish")) return "glassfish";
        if (lower.contains("liberty") || lower.contains("websphere")) return "liberty";
        if (lower.contains("jetty")) return "jetty";
        if (lower.contains("undertow")) return "undertow";
        return "servlet-container";
    }

    private static Platform match(String raw, Pattern pattern, String productPrefix, String vendor) {
        Matcher matcher = pattern.matcher(raw);
        if (!matcher.find()) {
            return null;
        }
        String version = matcher.group(1);
        return new Platform(productPrefix + version, version, vendor);
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
