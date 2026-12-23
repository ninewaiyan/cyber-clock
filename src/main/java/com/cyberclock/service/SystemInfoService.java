package com.cyberclock.service;

import com.cyberclock.config.AppMetadata;
import com.cyberclock.model.ApplicationInfo;
import com.cyberclock.model.DeploymentInfo;
import com.cyberclock.model.HealthStatus;
import com.cyberclock.model.HostInfo;
import com.cyberclock.model.MemoryInfo;
import com.cyberclock.model.OperatingSystemInfo;
import com.cyberclock.model.RuntimeInfo;
import com.cyberclock.model.SystemInfo;
import com.cyberclock.model.UptimeInfo;
import jakarta.servlet.ServletContext;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryUsage;
import java.lang.management.OperatingSystemMXBean;
import java.lang.management.RuntimeMXBean;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * Collects genuine runtime facts from the JVM, the servlet container and the
 * filtered build metadata. Nothing in this service is simulated, and no value
 * is specific to a single application server.
 */
public final class SystemInfoService {

    private static final String STARTED_AT_ATTRIBUTE = "com.cyberclock.application.startedAt";

    private final ServletContext context;
    private final AppMetadata metadata = AppMetadata.get();
    private final RuntimeMXBean runtimeMXBean = ManagementFactory.getRuntimeMXBean();
    private final OperatingSystemMXBean operatingSystemMXBean = ManagementFactory.getOperatingSystemMXBean();
    private final java.lang.management.MemoryMXBean memoryMXBean = ManagementFactory.getMemoryMXBean();
    private final HostInfoService hostInfoService = new HostInfoService();

    public SystemInfoService(ServletContext context) {
        this.context = context;
    }

    /** Registers the instant at which this web application was deployed. */
    public static void markApplicationStarted(ServletContext servletContext) {
        servletContext.setAttribute(STARTED_AT_ATTRIBUTE, Instant.now().truncatedTo(ChronoUnit.SECONDS));
    }

    public HealthStatus health() {
        Instant now = now();
        return new HealthStatus(
                "UP",
                true,
                metadata.name(),
                metadata.version(),
                metadata.buildNumber(),
                now.toString(),
                serverUptimeSeconds()
        );
    }

    public SystemInfo systemInfo() {
        Instant now = now();
        String serverInfo = context.getServerInfo() == null ? "unknown" : context.getServerInfo();
        String serverMode = resolveServerMode(serverInfo);
        ServerPlatformDetector.Platform platform = ServerPlatformDetector.detect(serverInfo);
        String contextPath = normalizeContextPath(context.getContextPath());
        long serverUptime = serverUptimeSeconds();
        Instant serverStartedAt = Instant.ofEpochMilli(runtimeMXBean.getStartTime()).truncatedTo(ChronoUnit.SECONDS);
        Instant applicationStartedAt = resolveApplicationStartedAt(serverStartedAt);
        long applicationUptime = Math.max(0L, Duration.between(applicationStartedAt, now).getSeconds());

        ApplicationInfo application = new ApplicationInfo(
                metadata.name(),
                metadata.version(),
                metadata.displayVersion(),
                metadata.buildNumber(),
                metadata.buildTimestamp(),
                metadata.description(),
                metadata.javaTarget(),
                metadata.jakartaEe()
        );

        DeploymentInfo deployment = new DeploymentInfo(
                resolveEnvironment(serverMode),
                serverMode,
                contextPath,
                metadata.artifact(),
                metadata.groupId(),
                metadata.packaging()
        );

        RuntimeInfo runtime = new RuntimeInfo(
                platform.product(),
                platform.version(),
                platform.vendor(),
                serverInfo,
                systemProperty("java.version"),
                systemProperty("java.vendor"),
                systemProperty("java.runtime.name"),
                systemProperty("java.vm.name"),
                systemProperty("java.vm.version"),
                systemProperty("java.vm.vendor"),
                context.getMajorVersion() + "." + context.getMinorVersion()
        );

        OperatingSystemInfo operatingSystem = new OperatingSystemInfo(
                safeText(operatingSystemMXBean.getName()),
                safeText(operatingSystemMXBean.getVersion()),
                safeText(operatingSystemMXBean.getArch()),
                operatingSystemMXBean.getAvailableProcessors(),
                operatingSystemMXBean.getSystemLoadAverage()
        );

        HostInfo host = hostInfoService.collect();
        MemoryInfo memory = collectMemory();
        UptimeInfo uptime = new UptimeInfo(
                serverUptime,
                serverStartedAt.toString(),
                applicationUptime,
                applicationStartedAt.toString()
        );

        return new SystemInfo(
                "UP",
                true,
                now.toString(),
                application,
                deployment,
                runtime,
                operatingSystem,
                host,
                memory,
                uptime
        );
    }

    private MemoryInfo collectMemory() {
        MemoryUsage heap = memoryMXBean.getHeapMemoryUsage();
        MemoryUsage nonHeap = memoryMXBean.getNonHeapMemoryUsage();
        return new MemoryInfo(
                heap.getUsed(),
                heap.getCommitted(),
                heap.getMax(),
                usagePercent(heap.getUsed(), heap.getMax(), heap.getCommitted()),
                nonHeap.getUsed(),
                nonHeap.getCommitted(),
                nonHeap.getMax(),
                usagePercent(nonHeap.getUsed(), nonHeap.getMax(), nonHeap.getCommitted())
        );
    }

    private static double usagePercent(long used, long max, long committed) {
        long ceiling = max > 0 ? max : committed;
        if (ceiling <= 0) {
            return 0.0;
        }
        double percent = Math.max(0.0, Math.min(100.0, (used * 100.0) / ceiling));
        return Math.round(percent * 10.0) / 10.0;
    }

    private long serverUptimeSeconds() {
        return Math.max(0L, runtimeMXBean.getUptime() / 1000L);
    }

    private Instant resolveApplicationStartedAt(Instant fallback) {
        Object value = context.getAttribute(STARTED_AT_ATTRIBUTE);
        return value instanceof Instant startedAt ? startedAt.truncatedTo(ChronoUnit.SECONDS) : fallback;
    }

    private static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.SECONDS);
    }

    private static String normalizeContextPath(String contextPath) {
        return contextPath == null || contextPath.isBlank() ? "/" : contextPath;
    }

    /**
     * Resolves the runtime mode. JBoss EAP/WildFly run modes are detected from
     * the standard JBoss system properties; other servers are classified by
     * vendor id from the container info.
     */
    private static String resolveServerMode(String serverInfo) {
        if (hasText(System.getProperty("jboss.domain.base.dir"))) {
            return "managed-domain";
        }
        if (hasText(System.getProperty("jboss.server.base.dir")) || hasText(System.getProperty("jboss.home.dir"))) {
            return "standalone";
        }
        return ServerPlatformDetector.modeFromServerInfo(serverInfo);
    }

    private static String resolveEnvironment(String serverMode) {
        String property = System.getProperty("cyberclock.environment");
        if (hasText(property)) {
            return property.trim();
        }
        String env = System.getenv("CYBERCLOCK_ENV");
        if (hasText(env)) {
            return env.trim();
        }
        if ("standalone".equals(serverMode) || "managed-domain".equals(serverMode)) {
            return serverMode;
        }
        return "local";
    }

    private static String systemProperty(String key) {
        return safeText(System.getProperty(key));
    }

    private static String safeText(String value) {
        return value == null || value.isBlank() ? "unknown" : value.trim();
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
