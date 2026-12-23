package com.stockflow.analytics.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

class CsvExportUtilTest {

    @Test
    void neutralizesFormulaInjectionPrefixes() {
        assertThat(CsvExportUtil.escapeCell("=SUM(A1:A2)")).isEqualTo("'=SUM(A1:A2)");
        assertThat(CsvExportUtil.escapeCell("+cmd|' /C calc'!A0")).isEqualTo("'+cmd|' /C calc'!A0");
        assertThat(CsvExportUtil.escapeCell("-10+20")).isEqualTo("'-10+20");
        assertThat(CsvExportUtil.escapeCell("@HYPERLINK(\"http://evil\")"))
                .isEqualTo("\"'@HYPERLINK(\"\"http://evil\"\")\"");
    }

    @Test
    void escapesCommasQuotesAndNewlines() {
        assertThat(CsvExportUtil.escapeCell("Widget, \"Pro\"")).isEqualTo("\"Widget, \"\"Pro\"\"\"");
        assertThat(CsvExportUtil.escapeCell("Line1\nLine2")).isEqualTo("\"Line1\nLine2\"");
        assertThat(CsvExportUtil.escapeCell(null)).isEmpty();
        assertThat(CsvExportUtil.escapeCell("Plain")).isEqualTo("Plain");
    }

    @Test
    void buildsValidCsvBytes() {
        byte[] bytes = CsvExportUtil.toCsvBytes(
                List.of("SKU", "Name"),
                List.of(List.of("SKU-1", "=EVIL()"))
        );
        String csv = new String(bytes, StandardCharsets.UTF_8);
        assertThat(csv).isEqualTo("SKU,Name\r\nSKU-1,'=EVIL()\r\n");
    }
}
