package com.cyberclock.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ServerPlatformDetectorTest {

    @Test
    void detectsJbossEapFromContainerInfo() {
        ServerPlatformDetector.Platform platform = ServerPlatformDetector.detectFromServerInfo(
                "JBoss EAP 8.1 (WildFly Core 27.1.0.Final-redhat-00010) - 2.3.18.SP1-redhat-00001");

        assertEquals("JBoss EAP 8.1", platform.product());
        assertEquals("8.1", platform.version());
        assertEquals("Red Hat", platform.vendor());
    }

    @Test
    void detectsTomcat10() {
        assertEquals(new ServerPlatformDetector.Platform("Apache Tomcat 10.1.34", "10.1.34", "Apache Software Foundation"),
                ServerPlatformDetector.detectFromServerInfo("Apache Tomcat/10.1.34"));
        assertEquals(new ServerPlatformDetector.Platform("Apache Tomcat 10.0.27", "10.0.27", "Apache Software Foundation"),
                ServerPlatformDetector.detectFromServerInfo("Apache Tomcat/10.0.27"));
    }

    @Test
    void detectsOracleWebLogic() {
        ServerPlatformDetector.Platform platform = ServerPlatformDetector.detectFromServerInfo(
                "WebLogic Server 14.1.1.0.0  Wed Sep 28 06:36:55 UTC 2022 1234567 ");

        assertEquals("Oracle WebLogic Server 14.1.1.0.0", platform.product());
        assertEquals("14.1.1.0.0", platform.version());
        assertEquals("Oracle", platform.vendor());
    }

    @Test
    void detectsOtherJakartaContainers() {
        assertEquals(new ServerPlatformDetector.Platform("GlassFish 7.0.0", "7.0.0", "Eclipse Foundation"),
                ServerPlatformDetector.detectFromServerInfo("GlassFish Server Open Source Edition 7.0.0"));
        assertEquals(new ServerPlatformDetector.Platform("Payara Server 6.2024.4", "6.2024.4", "Payara Services"),
                ServerPlatformDetector.detectFromServerInfo("Payara Server 6.2024.4 #badassfish"));
        assertEquals(new ServerPlatformDetector.Platform("Eclipse Jetty 12.0.14", "12.0.14", "Eclipse Foundation"),
                ServerPlatformDetector.detectFromServerInfo("jetty/12.0.14"));
        assertEquals(new ServerPlatformDetector.Platform("Open Liberty 24.0.0.11", "24.0.0.11", "Open Liberty"),
                ServerPlatformDetector.detectFromServerInfo("Open Liberty/24.0.0.11"));
        assertEquals(new ServerPlatformDetector.Platform("WildFly 27.0.1.Final", "27.0.1.Final", "WildFly Community"),
                ServerPlatformDetector.detectFromServerInfo("WildFly/27.0.1.Final"));
        assertEquals(new ServerPlatformDetector.Platform("Undertow 2.3.18.Final", "2.3.18.Final", "Red Hat"),
                ServerPlatformDetector.detectFromServerInfo("Undertow/2.3.18.Final"));
    }

    @Test
    void unknownContainerKeepsRawServerInfo() {
        ServerPlatformDetector.Platform platform = ServerPlatformDetector.detectFromServerInfo("Custom Servlet Engine 1.0");

        assertEquals("Custom Servlet Engine 1.0", platform.product());
        assertEquals("unknown", platform.version());
        assertEquals("unknown", platform.vendor());
    }

    @Test
    void mapsServerInfoToCoarseMode() {
        assertEquals("weblogic", ServerPlatformDetector.modeFromServerInfo("WebLogic Server 14.1.1.0.0"));
        assertEquals("tomcat", ServerPlatformDetector.modeFromServerInfo("Apache Tomcat/10.1.34"));
        assertEquals("glassfish", ServerPlatformDetector.modeFromServerInfo("Payara Server 6.2024.4"));
        assertEquals("jetty", ServerPlatformDetector.modeFromServerInfo("jetty/12.0.14"));
        assertEquals("liberty", ServerPlatformDetector.modeFromServerInfo("Open Liberty/24.0.0.11"));
        assertEquals("wildfly", ServerPlatformDetector.modeFromServerInfo("WildFly/27.0.1.Final"));
        assertEquals("servlet-container", ServerPlatformDetector.modeFromServerInfo("Custom Engine"));
        assertEquals("servlet-container", ServerPlatformDetector.modeFromServerInfo(null));
    }
}
