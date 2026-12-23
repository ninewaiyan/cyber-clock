package com.cyberclock.controller;

import com.cyberclock.model.ZoneCatalog;
import com.cyberclock.service.TimeZoneCatalogService;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/** Publishes the supported world-clock timezone catalog to the frontend. */
@WebServlet(name = "ZoneController", urlPatterns = "/api/zones", loadOnStartup = 1)
public class ZoneController extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private final transient TimeZoneCatalogService timeZoneCatalogService = new TimeZoneCatalogService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        ZoneCatalog catalog = timeZoneCatalogService.catalog();
        JsonResponse.write(response, HttpServletResponse.SC_OK, catalog);
    }
}
