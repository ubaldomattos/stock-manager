package br.com.stockmanager.report;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

class CsvWriterTest {

    @Test
    void startsWithUtf8BomAndUsesSemicolonAndCrlf() {
        byte[] bytes = new CsvWriter().row("a", "b").row("c", "d").toBytes();

        assertThat(bytes).startsWith(0xEF, 0xBB, 0xBF);
        assertThat(body(bytes)).isEqualTo("a;b\r\nc;d\r\n");
    }

    @Test
    void quotesCellsWithSeparatorQuotesOrLineBreaks() {
        String csv = body(new CsvWriter().row("Parafuso; M6", "Diz \"olá\"", "linha 1\nlinha 2", "simples").toBytes());

        assertThat(csv).isEqualTo("\"Parafuso; M6\";\"Diz \"\"olá\"\"\";\"linha 1\nlinha 2\";simples\r\n");
    }

    @Test
    void neutralizesSpreadsheetFormulasInText() {
        assertThat(CsvWriter.text("=1+1")).isEqualTo("'=1+1");
        assertThat(CsvWriter.text("+55 31")).isEqualTo("'+55 31");
        assertThat(CsvWriter.text("-desconto")).isEqualTo("'-desconto");
        assertThat(CsvWriter.text("@SUM(A1)")).isEqualTo("'@SUM(A1)");
        assertThat(CsvWriter.text("Caneta")).isEqualTo("Caneta");
        assertThat(CsvWriter.text(null)).isEmpty();
    }

    @Test
    void formatsNumbersMoneyAndDatesForBrazilianSpreadsheets() {
        assertThat(CsvWriter.integer(-4)).isEqualTo("-4");
        assertThat(CsvWriter.money(new BigDecimal("1234.5"))).isEqualTo("1234,50");
        assertThat(CsvWriter.money(new BigDecimal("0.10"))).isEqualTo("0,10");
        assertThat(CsvWriter.money(null)).isEmpty();
        assertThat(CsvWriter.date(LocalDate.of(2024, 2, 5))).isEqualTo("05/02/2024");
        assertThat(CsvWriter.dateTime(LocalDateTime.of(2024, 2, 5, 9, 7, 3))).isEqualTo("05/02/2024 09:07:03");
    }

    private static String body(byte[] bytes) {
        return new String(bytes, StandardCharsets.UTF_8).substring(1);
    }
}
