package br.com.stockmanager.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Cenário base: "Caneta azul" (Papelaria, saldo 10, custo 1,50) e "Detergente" (Limpeza, saldo 1,
 * mínimo 5, custo 2,25), além da categoria "Vazia", sem produtos.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ReportApiTest {

    private static final String TODAY = LocalDate.now().toString();

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private ObjectMapper json;

    private long stationery;
    private long cleaning;
    private long pen;
    private long detergent;

    @BeforeEach
    void setUp() throws Exception {
        stationery = createCategory("Papelaria");
        cleaning = createCategory("Limpeza");
        createCategory("Vazia");
        pen = createProduct("Caneta azul", "CAN-1", null, stationery, 10, 2, "1.50", "3.00");
        detergent = createProduct("Detergente", "DET-1", null, cleaning, 1, 5, "2.25", "4.10");
    }

    // ---------- CSV de produtos ----------

    @Test
    void productsCsvHasBomHeaderAndFormattedValues() throws Exception {
        MvcResult result = mvc.perform(get("/api/reports/products.csv"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", startsWith("text/csv")))
                .andExpect(header().string("Content-Disposition",
                        containsString("attachment; filename=\"produtos-" + TODAY + ".csv\"")))
                .andReturn();

        byte[] bytes = result.getResponse().getContentAsByteArray();
        assertThat(bytes).startsWith(0xEF, 0xBB, 0xBF);

        String[] lines = csvLines(result);
        assertThat(lines).hasSize(3);
        assertThat(lines[0]).isEqualTo("ID;SKU;Nome;Descrição;Categoria;Quantidade;Estoque mínimo;Preço de custo;"
                + "Preço de venda;Valor em estoque (custo);Situação;Estoque baixo;Criado em;Atualizado em");
        assertThat(lines[1]).startsWith(pen + ";CAN-1;Caneta azul;;Papelaria;10;2;1,50;3,00;15,00;Ativo;Não;");
        assertThat(lines[2]).startsWith(detergent + ";DET-1;Detergente;;Limpeza;1;5;2,25;4,10;2,25;Ativo;Sim;");
        assertThat(lines[1]).matches(".*;\\d{2}/\\d{2}/\\d{4} \\d{2}:\\d{2}:\\d{2};\\d{2}/\\d{2}/\\d{4} \\d{2}:\\d{2}:\\d{2}$");
    }

    @Test
    void productsCsvRespectsFilters() throws Exception {
        assertSingleRow(get("/api/reports/products.csv").param("categoryId", String.valueOf(cleaning)), "DET-1");
        assertSingleRow(get("/api/reports/products.csv").param("lowStock", "true"), "DET-1");
        assertSingleRow(get("/api/reports/products.csv").param("search", "caneta"), "CAN-1");
    }

    @Test
    void productsCsvEscapesSeparatorsQuotesLineBreaksAndFormulas() throws Exception {
        createProduct("Parafuso; \"M6\"", "ESC-1", "=1+1", stationery, 0, 0, "1.00", "2.00");
        createProduct("@SUM(A1)", "ESC-2", "linha 1\nlinha 2", stationery, 0, 0, "1.00", "2.00");

        String body = csvBody(mvc.perform(get("/api/reports/products.csv")).andReturn());

        assertThat(body).contains(";ESC-1;\"Parafuso; \"\"M6\"\"\";'=1+1;Papelaria;");
        assertThat(body).contains(";ESC-2;'@SUM(A1);\"linha 1\nlinha 2\";Papelaria;");
    }

    // ---------- CSV de movimentações ----------

    @Test
    void movementsCsvIsChronologicalWithReadableValues() throws Exception {
        exit(pen, 3, "2024-02-10", "Venda; balcão");
        entry(detergent, 4, "2024-03-05", null);

        String[] lines = csvLines(mvc.perform(get("/api/reports/movements.csv"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition",
                        containsString("filename=\"movimentacoes-" + TODAY + ".csv\"")))
                .andReturn());

        assertThat(lines).hasSize(5);
        assertThat(lines[0]).isEqualTo(
                "ID;Data;Registrado em;Tipo;SKU;Produto;Categoria;Quantidade;Saldo após;Observação;Estorno de");
        assertThat(lines[1]).contains(";10/02/2024;").contains(";Saída;CAN-1;Caneta azul;Papelaria;3;7;\"Venda; balcão\";")
                .endsWith(";");
        assertThat(lines[2]).contains(";05/03/2024;").contains(";Entrada;DET-1;Detergente;Limpeza;4;5;;");
        assertThat(lines[3]).contains(";Entrada;CAN-1;").contains(";Saldo inicial;");
    }

    @Test
    void movementsCsvFiltersByTypePeriodProductAndCategory() throws Exception {
        exit(pen, 3, "2024-02-10", null);
        entry(detergent, 4, "2024-03-05", null);

        assertSingleRow(get("/api/reports/movements.csv")
                .param("type", "IN").param("from", "2024-01-01").param("to", "2024-12-31"), "DET-1");
        assertThat(csvLines(mvc.perform(get("/api/reports/movements.csv")
                .param("categoryId", String.valueOf(stationery))).andReturn()))
                .hasSize(3);
        assertThat(csvLines(mvc.perform(get("/api/reports/movements.csv")
                .param("productId", String.valueOf(detergent))).andReturn()))
                .hasSize(3);
    }

    @Test
    void movementsCsvShowsReversedMovementId() throws Exception {
        exit(pen, 3, "2024-02-10", null);
        long exitId = jdbc.queryForObject("SELECT MAX(id) FROM stock_movement", Long.class);
        mvc.perform(post("/api/movements/" + exitId + "/reversal")).andExpect(status().isCreated());

        String[] lines = csvLines(mvc.perform(get("/api/reports/movements.csv")
                .param("productId", String.valueOf(pen))).andReturn());

        assertThat(lines[lines.length - 1]).contains(";Entrada;").endsWith(";" + exitId);
    }

    @Test
    void movementsCsvRejectsInvalidPeriodWithJsonError() throws Exception {
        mvc.perform(get("/api/reports/movements.csv").param("from", "2024-05-01").param("to", "2024-01-01"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value("A data inicial não pode ser posterior à data final."));
    }

    // ---------- relatórios em JSON ----------

    @Test
    void movementSummaryTotalsEntriesAndExitsPerProductInPeriod() throws Exception {
        exit(pen, 3, "2024-02-10", null);
        entry(detergent, 4, "2024-03-05", null);

        mvc.perform(get("/api/reports/movement-summary").param("from", "2024-01-01").param("to", "2024-12-31"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].productSku").value("CAN-1"))
                .andExpect(jsonPath("$[0].categoryName").value("Papelaria"))
                .andExpect(jsonPath("$[0].totalIn").value(0))
                .andExpect(jsonPath("$[0].totalOut").value(3))
                .andExpect(jsonPath("$[0].net").value(-3))
                .andExpect(jsonPath("$[0].movementCount").value(1))
                .andExpect(jsonPath("$[0].currentQuantity").value(7))
                .andExpect(jsonPath("$[1].productSku").value("DET-1"))
                .andExpect(jsonPath("$[1].net").value(4));

        mvc.perform(get("/api/reports/movement-summary"))
                .andExpect(jsonPath("$[0].totalIn").value(10))
                .andExpect(jsonPath("$[0].movementCount").value(2));
        mvc.perform(get("/api/reports/movement-summary").param("categoryId", String.valueOf(cleaning)))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].productSku").value("DET-1"));
        mvc.perform(get("/api/reports/movement-summary").param("from", "2030-01-01").param("to", "2030-01-31"))
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void stockByCategoryIncludesEmptyCategoriesInAlphabeticalOrder() throws Exception {
        mvc.perform(get("/api/reports/stock-by-category"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].categoryName").value("Limpeza"))
                .andExpect(jsonPath("$[0].activeProducts").value(1))
                .andExpect(jsonPath("$[0].totalUnits").value(1))
                .andExpect(jsonPath("$[0].stockValue").value(2.25))
                .andExpect(jsonPath("$[1].categoryName").value("Papelaria"))
                .andExpect(jsonPath("$[1].stockValue").value(15.00))
                .andExpect(jsonPath("$[2].categoryName").value("Vazia"))
                .andExpect(jsonPath("$[2].activeProducts").value(0))
                .andExpect(jsonPath("$[2].stockValue").value(0.00));
    }

    @Test
    void movementHistoryApiFiltersByCategory() throws Exception {
        mvc.perform(get("/api/movements").param("categoryId", String.valueOf(cleaning)))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].productSku").value("DET-1"));
    }

    // ---------- auxiliares ----------

    private long createCategory(String name) {
        jdbc.update("INSERT INTO category (name, created_at) VALUES (?, '2025-01-01 00:00:00.000')", name);
        return jdbc.queryForObject("SELECT id FROM category WHERE name = ?", Long.class, name);
    }

    private long createProduct(String name, String sku, String description, long categoryId, int quantity,
            int minStock, String cost, String sale) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("name", name);
        body.put("sku", sku);
        body.put("description", description);
        body.put("categoryId", categoryId);
        body.put("initialQuantity", quantity);
        body.put("minStock", minStock);
        body.put("costPrice", cost);
        body.put("salePrice", sale);
        mvc.perform(postJson("/api/products", body)).andExpect(status().isCreated());
        return jdbc.queryForObject("SELECT id FROM product WHERE sku = ?", Long.class, sku);
    }

    private void entry(long productId, int quantity, String date, String note) throws Exception {
        mvc.perform(postJson("/api/movements/entries", movement(productId, quantity, date, note)))
                .andExpect(status().isCreated());
    }

    private void exit(long productId, int quantity, String date, String note) throws Exception {
        mvc.perform(postJson("/api/movements/exits", movement(productId, quantity, date, note)))
                .andExpect(status().isCreated());
    }

    private static Map<String, Object> movement(long productId, int quantity, String date, String note) {
        Map<String, Object> body = new HashMap<>();
        body.put("productId", productId);
        body.put("quantity", quantity);
        body.put("movementDate", date);
        body.put("note", note);
        return body;
    }

    private MockHttpServletRequestBuilder postJson(String url, Object body) throws Exception {
        return post(url).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
    }

    /** Confere que o CSV tem cabeçalho e exatamente uma linha de dados, contendo o texto esperado. */
    private void assertSingleRow(MockHttpServletRequestBuilder request, String expected) throws Exception {
        String[] lines = csvLines(mvc.perform(request).andExpect(status().isOk()).andReturn());
        assertThat(lines).hasSize(2);
        assertThat(lines[1]).contains(expected);
    }

    /** Corpo do CSV sem o BOM. */
    private static String csvBody(MvcResult result) {
        String content = new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
        return content.startsWith("\uFEFF") ? content.substring(1) : content;
    }

    private static String[] csvLines(MvcResult result) {
        return csvBody(result).split("\r\n");
    }
}
