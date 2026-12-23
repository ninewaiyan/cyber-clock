package com.cyberclock.controller;

import com.cyberclock.model.SystemInfo;
import com.cyberclock.service.SystemInfoService;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/** Returns application, runtime, OS, memory and uptime information as JSON. */
@WebServlet(name = "InfoController", urlPatterns = "/api/info", loadOnStartup = 1)
public class InfoController extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private transient SystemInfoService systemInfoService;

    @Override
    public void init() throws ServletException {
        systemInfoService = new SystemInfoService(getServletContext());
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        SystemInfo info = systemInfoService.systemInfo();
        JsonResponse.write(response, HttpServletResponse.SC_OK, info);
    }
}
