package com.fuyue.formatconverter.task;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class SpreadsheetValueParserTest {
    @Test
    void parsesGroupedNumbersAndChineseDatesConservatively() {
        SpreadsheetValueParser.ParsedValue grouped = SpreadsheetValueParser.parse("1,234.50");
        assertEquals(SpreadsheetValueParser.ValueKind.NUMBER, grouped.kind());
        assertEquals(1234.5d, grouped.number(), 0.0001d);

        SpreadsheetValueParser.ParsedValue date = SpreadsheetValueParser.parse("2026年10月11日");
        assertEquals(SpreadsheetValueParser.ValueKind.DATE, date.kind());
        assertEquals("2026-10-11", date.date().toString());
    }

    @Test
    void datesRequireConsistentSeparators() {
        for (String value : new String[]{"2024-2-29", "2024/2/29", "2024.2.29", "2024年2月29日"}) {
            SpreadsheetValueParser.ParsedValue parsed = SpreadsheetValueParser.parse(value);
            assertEquals(SpreadsheetValueParser.ValueKind.DATE, parsed.kind(), value);
            assertEquals("2024-02-29", parsed.date().toString(), value);
        }
        for (String value : new String[]{"2024-2/29", "2024/2-29", "2024.2/29", "2023-2-29"}) {
            assertEquals(SpreadsheetValueParser.ValueKind.TEXT, SpreadsheetValueParser.parse(value).kind(), value);
        }
    }

    @Test
    void keepsIdentifiersMultilineTextAndUnsafeFormulasLiteral() {
        for (String value : new String[]{"00123", "-00123", "12\n34", "=WEBSERVICE(A1)", "=A1+SUM(B1)"}) {
            SpreadsheetValueParser.ParsedValue parsed = SpreadsheetValueParser.parse(value);
            assertEquals(SpreadsheetValueParser.ValueKind.TEXT, parsed.kind(), value);
            assertNull(parsed.value(), value);
        }
    }
}
