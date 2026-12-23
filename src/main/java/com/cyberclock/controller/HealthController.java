package com.cyberclock.controller;

import com.cyberclock.model.HealthStatus;
import com.cyberclock.service.SystemInfoService;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * Liveness/readiness endpoint. CyberClock has no external dependencies, so a
 * responsive JVM means the application is available.
 */
@WebServlet(name = "HealthController", urlPatterns = {"/api/health", "/health"}, loadOnStartup = 1)
public class HealthController extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private transient SystemInfoService systemInfoService;

    @Override
    public void init() throws ServletException {
        systemInfoService = new SystemInfoService(getServletContext());
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HealthStatus health = systemInfoService.health();
        JsonResponse.write(response, HttpServletResponse.SC_OK, health);
    }
}
