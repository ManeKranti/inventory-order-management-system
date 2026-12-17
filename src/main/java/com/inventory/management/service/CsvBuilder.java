package com.inventory.management.service;

import java.math.BigDecimal;

/**
 * Builds the text of a CSV file (comma separated values, opens in Excel).
 * The text starts with a byte-order mark so that Excel reads it as UTF-8.
 */
final class CsvBuilder {

    private final StringBuilder text = new StringBuilder("\uFEFF");

    /** Adds one line. Every cell is made safe by escape. */
    CsvBuilder row(Object... cells) {
        for (int i = 0; i < cells.length; i++) {
            if (i > 0) {
                text.append(',');
            }
            text.append(escape(cells[i]));
        }
        text.append("\r\n");
        return this;
    }

    String build() {
        return text.toString();
    }

    /**
     * Turns a value into a safe CSV cell:
     * - null becomes an empty cell;
     * - numbers are written as they are;
     * - text that starts with = + - or @ gets a leading apostrophe, so Excel never runs it as a formula;
     * - text with a comma, a quote or a line break is put in quotes (quotes inside are doubled).
     */
    static String escape(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof BigDecimal number) {
            return number.toPlainString();
        }
        if (value instanceof Number number) {
            return number.toString();
        }

        String content = value.toString();
        if (value instanceof String && !content.isEmpty() && "=+-@".indexOf(content.charAt(0)) >= 0) {
            content = "'" + content;
        }
        boolean needsQuotes = content.contains(",") || content.contains("\"")
                || content.contains("\n") || content.contains("\r");
        content = content.replace("\"", "\"\"");
        return needsQuotes ? "\"" + content + "\"" : content;
    }
}