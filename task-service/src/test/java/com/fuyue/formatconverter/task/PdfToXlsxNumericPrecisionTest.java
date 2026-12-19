package com.fuyue.formatconverter.task;

import com.fuyue.formatconverter.parser.ParseLimits;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PdfToXlsxNumericPrecisionTest {
    @TempDir Path temp;

    @Test
    void protectsValuesBeyondExcelPrecisionWithoutChangingUnambiguousShorterValues() {
        for (String raw : new String[]{"123456789012345.6789", "-123456789012345.6789",
                "1,234,567,890,123.456", "12345678.12345678%", "0001234567890123", "1234567890123450"}) {
            assertEquals(SpreadsheetValueParser.ValueKind.TEXT, SpreadsheetValueParser.parse(raw).kind(), raw);
        }
        for (String raw : new String[]{"123456789012345", "1234567890123.4500", "0.00000001"}) {
            assertEquals(SpreadsheetValueParser.ValueKind.NUMBER, SpreadsheetValueParser.parse(raw).kind(), raw);
        }
        var percent = SpreadsheetValueParser.parse("1234567.12345678%");
        assertEquals(SpreadsheetValueParser.ValueKind.PERCENT, percent.kind());
        assertEquals(12345.6712345678, percent.number(), 0.0000000001);
    }

    @Test
    void exportsOverPrecisionValuesAsOriginalTextAndKeepsPreciseNumbersUsable() throws Exception {
        String[] sourceText = {"123456789012345.6789", "1,234,567,890,123.456", "12345678.12345678%",
                "1234567890123.4500", "12.50%", "0001234567890123"};
        Path source = temp.resolve("precision.pdf");
        try (PDDocument pdf = new PDDocument()) {
            PDPage page = new PDPage(new PDRectangle(990, 500));
            pdf.addPage(page);
            try (PDPageContentStream content = new PDPageContentStream(pdf, page)) {
                var font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
                for (float x = 40; x <= 940; x += 150) {
                    content.moveTo(x, 200);
                    content.lineTo(x, 350);
                }
                for (float y : new float[]{200, 250, 300, 350}) {
                    content.moveTo(40, y);
                    content.lineTo(940, y);
                }
                content.stroke();
                for (int column = 0; column < sourceText.length; column++) {
                    content.beginText();
                    content.setFont(font, 12);
                    content.newLineAtOffset(50 + column * 150, 322);
                    content.showText(sourceText[column]);
                    content.endText();
                }
            }
            pdf.save(source.toFile());
        }

        Path output = temp.resolve("precision.xlsx");
        new PdfToXlsxConverter().convert(new ConversionInput("precision.pdf", "application/pdf",
                        Files.size(source), source), temp.resolve("work"), output,
                ParseLimits.defaults(), (stage, percent) -> { });

        try (XSSFWorkbook workbook = new XSSFWorkbook(Files.newInputStream(output))) {
            var row = workbook.getSheetAt(0).getRow(0);
            for (int column : new int[]{0, 1, 2, 5}) {
                assertEquals(CellType.STRING, row.getCell(column).getCellType(), sourceText[column]);
                assertEquals(sourceText[column], row.getCell(column).getStringCellValue());
            }
            assertEquals(CellType.NUMERIC, row.getCell(3).getCellType());
            assertEquals(1234567890123.45, row.getCell(3).getNumericCellValue());
            assertEquals(CellType.NUMERIC, row.getCell(4).getCellType());
            assertEquals(0.125, row.getCell(4).getNumericCellValue());
            assertEquals("0.00%", row.getCell(4).getCellStyle().getDataFormatString());
        }
    }
}
