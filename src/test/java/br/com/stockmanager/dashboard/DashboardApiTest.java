package br.com.stockmanager.dashboard;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** Cada teste roda em uma transação desfeita ao final, mantendo o banco limpo entre eles. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class DashboardApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void emptyDashboardReturnsZeros() throws Exception {
        mvc.perform(get("/api/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeProducts").value(0))
                .andExpect(jsonPath("$.categories").value(0))
                .andExpect(jsonPath("$.lowStockCount").value(0))
                .andExpect(jsonPath("$.lowStockProducts", hasSize(0)))
                .andExpect(jsonPath("$.recentMovements", hasSize(0)))
                .andExpect(content().string(containsString("\"stockValue\":0.00")));
    }

    @Test
    void summarizesActiveProductsOnly() throws Exception {
        long food = createCategory("Alimentos");
        createCategory("Vazia");
        createProduct("Arroz", "ARR-1", food, 10, 2, "1.50");   // ok: 10 × 1,50 = 15,00
        createProduct("Feijão", "FEI-1", food, 1, 5, "0.10");   // baixo: 1 × 0,10 = 0,10
        createProduct("Sal", "SAL-1", food, 0, 0, "2.00");      // baixo: 0 <= 0
        long inactive = createProduct("Antigo", "ANT-1", food, 3, 10, "100.00");
        mvc.perform(patch("/api/products/" + inactive + "/status").contentType(MediaType.APPLICATION_JSON)
                .content("{\"active\":false}")).andExpect(status().isOk());

        mvc.perform(get("/api/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeProducts").value(3))
                .andExpect(jsonPath("$.categories").value(2))
                .andExpect(content().string(containsString("\"stockValue\":15.10")))
                .andExpect(jsonPath("$.lowStockCount").value(2))
                // Feijão (1 − 5 = −4) é mais crítico que Sal (0 − 0 = 0).
                .andExpect(jsonPath("$.lowStockProducts[0].sku").value("FEI-1"))
                .andExpect(jsonPath("$.lowStockProducts[1].sku").value("SAL-1"));
    }

    @Test
    void stockValueUsesExactDecimalArithmetic() throws Exception {
        long category = createCategory("Precisão");
        // Em ponto flutuante, 3 × 0,10 resultaria em 0,30000000000000004.
        createProduct("Bala", "BAL-1", category, 3, 0, "0.10");

        mvc.perform(get("/api/dashboard"))
                .andExpect(content().string(containsString("\"stockValue\":0.30")));
    }

    @Test
    void recentMovementsAreListedNewestFirst() throws Exception {
        long category = createCategory("Recentes");
        long product = createProduct("Caderno", "CAD-1", category, 10, 0, "5.00");
        mvc.perform(post("/api/movements/exits").contentType(MediaType.APPLICATION_JSON)
                .content("{\"productId\":" + product + ",\"quantity\":3,\"movementDate\":\"2024-01-01\"}"))
                .andExpect(status().isCreated());

        // A saída tem data informada mais antiga, mas foi registrada por último.
        mvc.perform(get("/api/dashboard"))
                .andExpect(jsonPath("$.recentMovements", hasSize(2)))
                .andExpect(jsonPath("$.recentMovements[0].type").value("OUT"))
                .andExpect(jsonPath("$.recentMovements[0].balanceAfter").value(7))
                .andExpect(jsonPath("$.recentMovements[1].note").value("Saldo inicial"));
    }

    @Test
    void recentMovementsAreLimitedToTen() throws Exception {
        long category = createCategory("Limite");
        long product = createProduct("Lixa", "LIX-1", category, 0, 0, "1.00");
        String today = LocalDate.now().toString();
        for (int i = 0; i < 12; i++) {
            mvc.perform(post("/api/movements/entries").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"productId\":" + product + ",\"quantity\":1,\"movementDate\":\"" + today + "\"}"))
                    .andExpect(status().isCreated());
        }

        mvc.perform(get("/api/dashboard"))
                .andExpect(jsonPath("$.recentMovements", hasSize(10)))
                .andExpect(jsonPath("$.recentMovements[0].balanceAfter").value(12));
    }

    @Test
    void dedicatedLowStockListingOrdersMostCriticalFirst() throws Exception {
        long category = createCategory("Alertas");
        createProduct("Bem abastecido", "OK-1", category, 50, 5, "1.00");
        createProduct("No limite", "LIM-1", category, 5, 5, "1.00");
        createProduct("Zerado", "ZER-1", category, 0, 8, "1.00");

        mvc.perform(get("/api/products/low-stock"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].sku").value("ZER-1"))
                .andExpect(jsonPath("$[0].lowStock").value(true))
                .andExpect(jsonPath("$[1].sku").value("LIM-1"));
    }

    private long createCategory(String name) {
        jdbc.update("INSERT INTO category (name, created_at) VALUES (?, '2025-01-01 00:00:00.000')", name);
        return jdbc.queryForObject("SELECT id FROM category WHERE name = ?", Long.class, name);
    }

    private long createProduct(String name, String sku, long categoryId, int quantity, int minStock, String cost)
            throws Exception {
        mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON).content("""
                {"name":"%s","sku":"%s","categoryId":%d,"initialQuantity":%d,"minStock":%d,
                 "costPrice":%s,"salePrice":99.00}
                """.formatted(name, sku, categoryId, quantity, minStock, cost)))
                .andExpect(status().isCreated());
        return jdbc.queryForObject("SELECT id FROM product WHERE sku = ?", Long.class, sku);
    }
}
