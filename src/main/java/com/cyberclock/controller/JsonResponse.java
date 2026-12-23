package com.cyberclock.controller;

import com.cyberclock.util.Json;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;

/** Writes a JSON model with the response headers expected by the SOC frontend. */
final class JsonResponse {

    private JsonResponse() {
    }

    static void write(HttpServletResponse response, int status, Object body) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        PrintWriter writer = response.getWriter();
        writer.write(Json.stringify(body));
        writer.write('\n');
    }
}
