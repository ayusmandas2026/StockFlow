package com.stockflow.analytics.service;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Collectors;

public final class CsvExportUtil {

    private CsvExportUtil() {
    }

    public static byte[] toCsvBytes(List<String> headers, List<List<Object>> rows) {
        StringBuilder sb = new StringBuilder();
        sb.append(headers.stream().map(CsvExportUtil::escapeCell).collect(Collectors.joining(",")));
        sb.append("\r\n");
        for (List<Object> row : rows) {
            sb.append(row.stream()
                    .map(value -> escapeCell(value == null ? "" : value.toString()))
                    .collect(Collectors.joining(",")));
            sb.append("\r\n");
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    public static String escapeCell(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        String sanitized = neutralizeFormula(raw);
        boolean needsQuotes = sanitized.contains(",")
                || sanitized.contains("\"")
                || sanitized.contains("\n")
                || sanitized.contains("\r");
        if (needsQuotes) {
            return "\"" + sanitized.replace("\"", "\"\"") + "\"";
        }
        return sanitized;
    }

    static String neutralizeFormula(String value) {
        char first = value.charAt(0);
        if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
            return "'" + value;
        }
        return value;
    }
}
