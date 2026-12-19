package com.fuyue.formatconverter.task;

import com.fuyue.formatconverter.model.WarningCode;
import com.fuyue.formatconverter.parser.ParseLimits;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.util.Matrix;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PdfToDocxObliqueTextTest {
    @TempDir Path temp;

    @Test
    void warnsOnlyOnThePageWithObliqueNativeTextAndKeepsItEditable() throws Exception {
        Path source = temp.resolve("oblique.pdf");
        try (PDDocument pdf = new PDDocument()) {
            addPage(pdf, 0, "STRAIGHT42");
            addPage(pdf, -25, "OBLIQUE25");
            pdf.save(source.toFile());
        }

        Path output = temp.resolve("oblique.docx");
        ConversionOutput result = new PdfToDocxConverter().convert(
                new ConversionInput("oblique.pdf", "application/pdf", Files.size(source), source),
                temp.resolve("work"), output, ParseLimits.defaults(), (stage, progress) -> { });
        try (var input = Files.newInputStream(output); XWPFDocument word = new XWPFDocument(input)) {
            var text = word.getDocument().getDomNode().getOwnerDocument()
                    .getElementsByTagNameNS("http://schemas.openxmlformats.org/wordprocessingml/2006/main", "t");
            StringBuilder editable = new StringBuilder();
            for (int i = 0; i < text.getLength(); i++) {
                var value = text.item(i).getFirstChild();
                if (value != null) editable.append(value.getNodeValue());
            }
            String letters = editable.toString().replaceAll("\\s+", "");
            assertTrue(letters.contains("STRAIGHT42"), letters);
            assertTrue(letters.contains("OBLIQUE25"), letters);
        }

        assertEquals(List.of(2), result.warnings().stream()
                .filter(warning -> warning.code() == WarningCode.UNSUPPORTED_TEXT_TRANSFORM)
                .map(warning -> warning.pageNumber()).toList());
    }

    private static void addPage(PDDocument pdf, double degrees, String text) throws Exception {
        PDPage page = new PDPage(PDRectangle.A4);
        pdf.addPage(page);
        try (PDPageContentStream content = new PDPageContentStream(pdf, page)) {
            content.beginText();
            content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 14);
            content.setTextMatrix(Matrix.getRotateInstance(Math.toRadians(degrees), 120, 620));
            content.showText(text);
            content.endText();
        }
    }
}
