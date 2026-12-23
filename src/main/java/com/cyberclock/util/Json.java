package com.cyberclock.util;

import java.lang.reflect.RecordComponent;
import java.util.Iterator;
import java.util.Map;

/**
 * Minimal, dependency-free JSON serializer for maps, iterables, records and
 * scalar values. Keeps the WAR free of third-party JSON libraries.
 */
public final class Json {

    private Json() {
    }

    public static String stringify(Object value) {
        StringBuilder out = new StringBuilder(512);
        write(value, out, 0);
        return out.toString();
    }

    private static void write(Object value, StringBuilder out, int depth) {
        if (value == null) {
            out.append("null");
        } else if (value instanceof String text) {
            out.append('"').append(escape(text)).append('"');
        } else if (value instanceof Boolean) {
            out.append(value);
        } else if (value instanceof Double number) {
            out.append(Double.isFinite(number) ? number : "null");
        } else if (value instanceof Float number) {
            out.append(Float.isFinite(number) ? number : "null");
        } else if (value instanceof Number) {
            out.append(value);
        } else if (value instanceof Map<?, ?> map) {
            writeMap(map, out, depth);
        } else if (value instanceof Iterable<?> items) {
            writeIterable(items, out, depth);
        } else if (value instanceof Enum<?> constant) {
            out.append('"').append(escape(constant.name())).append('"');
        } else if (value.getClass().isRecord()) {
            writeRecord(value, out, depth);
        } else {
            out.append('"').append(escape(String.valueOf(value))).append('"');
        }
    }

    private static void writeMap(Map<?, ?> map, StringBuilder out, int depth) {
        if (map.isEmpty()) {
            out.append("{}");
            return;
        }
        out.append("{\n");
        Iterator<? extends Map.Entry<?, ?>> iterator = map.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<?, ?> entry = iterator.next();
            indent(out, depth + 1);
            out.append('"').append(escape(String.valueOf(entry.getKey()))).append("\": ");
            write(entry.getValue(), out, depth + 1);
            if (iterator.hasNext()) {
                out.append(',');
            }
            out.append('\n');
        }
        indent(out, depth);
        out.append('}');
    }

    private static void writeIterable(Iterable<?> items, StringBuilder out, int depth) {
        Iterator<?> iterator = items.iterator();
        if (!iterator.hasNext()) {
            out.append("[]");
            return;
        }
        out.append("[\n");
        while (iterator.hasNext()) {
            indent(out, depth + 1);
            write(iterator.next(), out, depth + 1);
            if (iterator.hasNext()) {
                out.append(',');
            }
            out.append('\n');
        }
        indent(out, depth);
        out.append(']');
    }

    private static void writeRecord(Object record, StringBuilder out, int depth) {
        RecordComponent[] components = record.getClass().getRecordComponents();
        if (components.length == 0) {
            out.append("{}");
            return;
        }
        out.append("{\n");
        for (int i = 0; i < components.length; i++) {
            RecordComponent component = components[i];
            Object componentValue;
            try {
                componentValue = component.getAccessor().invoke(record);
            } catch (ReflectiveOperationException exception) {
                throw new IllegalStateException(
                        "Cannot read record component '" + component.getName() + "'", exception);
            }
            indent(out, depth + 1);
            out.append('"').append(escape(component.getName())).append("\": ");
            write(componentValue, out, depth + 1);
            if (i < components.length - 1) {
                out.append(',');
            }
            out.append('\n');
        }
        indent(out, depth);
        out.append('}');
    }

    private static void indent(StringBuilder out, int depth) {
        out.append("  ".repeat(depth));
    }

    static String escape(String value) {
        StringBuilder out = new StringBuilder(value.length() + 16);
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\b' -> out.append("\\b");
                case '\f' -> out.append("\\f");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (c < 0x20) {
                        out.append(String.format("\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
                }
            }
        }
        return out.toString();
    }
}
