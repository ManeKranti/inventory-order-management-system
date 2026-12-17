package com.inventory.management.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

/**
 * Checks that CSV cells are written safely. These are plain unit tests (no database).
 */
class CsvBuilderTests {

    @Test
    void plainValuesAreWrittenAsTheyAre() {
        assertEquals("", CsvBuilder.escape(null));
        assertEquals("plain text", CsvBuilder.escape("plain text"));
        assertEquals("42", CsvBuilder.escape(42));
        assertEquals("-5", CsvBuilder.escape(-5));
        assertEquals("12.50", CsvBuilder.escape(new BigDecimal("12.50")));
    }

    @Test
    void commasQuotesAndLineBreaksArePutInQuotes() {
        assertEquals("\"a,b\"", CsvBuilder.escape("a,b"));
        assertEquals("\"say \"\"hi\"\"\"", CsvBuilder.escape("say \"hi\""));
        assertEquals("\"line1\nline2\"", CsvBuilder.escape("line1\nline2"));
    }

    @Test
    void textThatCouldRunAsAFormulaGetsAnApostrophe() {
        assertEquals("'=1+1", CsvBuilder.escape("=1+1"));
        assertEquals("'+91 98765", CsvBuilder.escape("+91 98765"));
        assertEquals("'-cmd", CsvBuilder.escape("-cmd"));
        assertEquals("'@SUM(A1)", CsvBuilder.escape("@SUM(A1)"));
    }

    @Test
    void theFileStartsWithAByteOrderMarkAndEveryRowEndsWithALineBreak() {
        String csv = new CsvBuilder().row("a", "b").row(1, null).build();

        assertTrue(csv.startsWith("\uFEFF"));
        assertEquals("\uFEFFa,b\r\n1,\r\n", csv);
    }
}