package com.cyberclock.model;

/** Deployment context, derived from the servlet container and environment settings. */
public record DeploymentInfo(
        String environment,
        String serverMode,
        String contextPath,
        String artifact,
        String groupId,
        String packaging
) {
}
