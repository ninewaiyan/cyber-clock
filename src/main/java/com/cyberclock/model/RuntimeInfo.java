package com.cyberclock.model;

/** Java, JVM and application-server runtime facts. */
public record RuntimeInfo(
        String serverProduct,
        String serverVersion,
        String serverVendor,
        String serverInfo,
        String javaVersion,
        String javaVendor,
        String javaRuntimeName,
        String jvmName,
        String jvmVersion,
        String jvmVendor,
        String servletVersion
) {
}
