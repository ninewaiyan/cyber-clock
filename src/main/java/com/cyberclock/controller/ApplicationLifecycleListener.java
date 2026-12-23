package com.cyberclock.controller;

import com.cyberclock.config.AppMetadata;
import com.cyberclock.service.SystemInfoService;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;

/**
 * Records when this web application was deployed so application uptime can be
 * reported independently from the JVM/server uptime.
 */
@WebListener
public class ApplicationLifecycleListener implements ServletContextListener {

    @Override
    public void contextInitialized(ServletContextEvent event) {
        SystemInfoService.markApplicationStarted(event.getServletContext());
        AppMetadata metadata = AppMetadata.get();
        event.getServletContext().log(
                metadata.displayVersion() + " (build #" + metadata.buildNumber() + ") initialized");
    }
}
