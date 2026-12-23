package com.cyberclock.util;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class JsonTest {

    public record DemoRecord(String name, int count, boolean active, List<String> tags) {
    }

    @Test
    void escapesQuotesBackslashesAndControlCharacters() {
        assertEquals("plain", Json.escape("plain"));
        assertEquals("say \\\"hi\\\"", Json.escape("say \"hi\""));
        assertEquals("a\\\\b", Json.escape("a\\b"));
        assertEquals("line1\\nline2\\t!", Json.escape("line1\nline2\t!"));
        assertEquals("\\u0001", Json.escape("\u0001"));
    }

    @Test
    void serializesNestedMapsAndListsWithStableOrder() {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("status", "UP");
        root.put("version", "1.0.0");
        root.put("available", true);
        root.put("uptimeSeconds", 42L);
        root.put("headers", List.of("CSP", "XFO"));
        root.put("absent", null);

        String expected = """
                {
                  "status": "UP",
                  "version": "1.0.0",
                  "available": true,
                  "uptimeSeconds": 42,
                  "headers": [
                    "CSP",
                    "XFO"
                  ],
                  "absent": null
                }""";

        assertEquals(expected, Json.stringify(root));
    }

    @Test
    void serializesJavaRecordsAsJsonObjects() {
        DemoRecord record = new DemoRecord("CyberClock", 8, true, List.of("UTC", "Asia/Yangon"));

        String json = Json.stringify(record);

        assertEquals("""
                {
                  "name": "CyberClock",
                  "count": 8,
                  "active": true,
                  "tags": [
                    "UTC",
                    "Asia/Yangon"
                  ]
                }""", json);
    }

    @Test
    void serializesEmptyContainersCompactly() {
        assertEquals("{}", Json.stringify(Map.of()));
        assertEquals("[]", Json.stringify(List.of()));
    }
}
