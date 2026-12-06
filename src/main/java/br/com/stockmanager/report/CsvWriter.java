package br.com.stockmanager.report;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * Monta arquivos CSV no formato esperado pelo Excel em português:
 * <ul>
 *   <li>UTF-8 com BOM, para os acentos aparecerem corretamente;</li>
 *   <li>ponto e vírgula como separador, já que a vírgula é o separador decimal;</li>
 *   <li>valores com vírgula decimal e datas em dd/MM/yyyy;</li>
 *   <li>aspas e quebras de linha escapadas conforme a RFC 4180.</li>
 * </ul>
 * Textos vindos do usuário passam por {@link #text(String)}, que neutraliza fórmulas (injeção de CSV).
 */
public final class CsvWriter {

    private static final String BOM = "\uFEFF";
    private static final String SEPARATOR = ";";
    private static final String LINE_END = "\r\n";
    private static final String FORMULA_START = "=+-@\t\r";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    private final StringBuilder content = new StringBuilder(BOM);

    public CsvWriter row(String... cells) {
        content.append(Arrays.stream(cells).map(CsvWriter::quote).collect(Collectors.joining(SEPARATOR)))
                .append(LINE_END);
        return this;
    }

    public byte[] toBytes() {
        return content.toString().getBytes(StandardCharsets.UTF_8);
    }

    /**
     * Texto livre. Se começar com um caractere que a planilha interpretaria como fórmula,
     * recebe um apóstrofo na frente para ser exibido como texto.
     */
    public static String text(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        return FORMULA_START.indexOf(value.charAt(0)) >= 0 ? "'" + value : value;
    }

    public static String integer(long value) {
        return Long.toString(value);
    }

    public static String money(BigDecimal value) {
        return value == null ? "" : value.setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',');
    }

    public static String date(LocalDate value) {
        return value == null ? "" : DATE.format(value);
    }

    public static String dateTime(LocalDateTime value) {
        return value == null ? "" : DATE_TIME.format(value);
    }

    private static String quote(String cell) {
        if (cell == null) {
            return "";
        }
        boolean needsQuotes = cell.contains(SEPARATOR) || cell.contains("\"") || cell.contains("\n")
                || cell.contains("\r");
        return needsQuotes ? "\"" + cell.replace("\"", "\"\"") + "\"" : cell;
    }
}
