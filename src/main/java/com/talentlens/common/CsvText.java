package com.talentlens.common;

/**
 * Formats free-text values for CSV files (RFC 4180) that recruiters open in a spreadsheet.
 */
public final class CsvText {

    private CsvText() {
    }

    /**
     * Quotes a free-text value when needed, doubling embedded quotes. Values starting with a character a
     * spreadsheet would treat as a formula are prefixed with an apostrophe so they open as plain text.
     */
    public static String of(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        String safe = "=+-@\t\r".indexOf(value.charAt(0)) >= 0 ? "'" + value : value;
        if (safe.contains(",") || safe.contains("\"") || safe.contains("\n") || safe.contains("\r")) {
            return "\"" + safe.replace("\"", "\"\"") + "\"";
        }
        return safe;
    }
}
