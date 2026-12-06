package br.com.stockmanager.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** Cada teste roda em uma transação desfeita ao final, mantendo o banco limpo entre eles. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ProductApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    private long categoryId;

    @BeforeEach
    void createCategory() {
        jdbc.update("INSERT INTO category (name, created_at) VALUES ('Geral', '2025-01-01 00:00:00.000')");
        categoryId = jdbc.queryForObject("SELECT id FROM category WHERE name = 'Geral'", Long.class);
    }

    // ---------- cadastro ----------

    @Test
    void createsProductWithInitialQuantityAndRecordsInitialMovement() throws Exception {
        createProduct("Caneta", "CAN-001", 10, 3, "1.50", "3.00")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Caneta"))
                .andExpect(jsonPath("$.sku").value("CAN-001"))
                .andExpect(jsonPath("$.categoryName").value("Geral"))
                .andExpect(jsonPath("$.quantity").value(10))
                .andExpect(jsonPath("$.minStock").value(3))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.lowStock").value(false))
                .andExpect(jsonPath("$.createdAt").isNotEmpty());

        long id = jdbc.queryForObject("SELECT id FROM product WHERE sku = 'CAN-001'", Long.class);
        Map<String, Object> movement = jdbc.queryForMap(
                "SELECT type, quantity, balance_after, note FROM stock_movement WHERE product_id = ?", id);
        assertThat(movement).containsEntry("type", "IN").containsEntry("quantity", 10)
                .containsEntry("balance_after", 10).containsEntry("note", "Saldo inicial");
    }

    @Test
    void createsProductWithoutInitialQuantityAndWithoutMovement() throws Exception {
        createProduct("Lápis", "LAP-001", null, 0, "0.50", "1.00")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.quantity").value(0));

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM stock_movement", Integer.class)).isZero();
    }

    @Test
    void normalizesSkuToUpperCase() throws Exception {
        createProduct("Borracha", "  bor-01 ", 0, 0, "0.30", "0.80")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sku").value("BOR-01"));
    }

    @Test
    void rejectsDuplicateSkuIgnoringCase() throws Exception {
        createProduct("Régua", "REG-01", 0, 0, "1.00", "2.00").andExpect(status().isCreated());

        createProduct("Régua 30cm", "reg-01", 0, 0, "1.00", "2.00")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Já existe um produto com o SKU 'REG-01'."));
    }

    @Test
    void rejectsInvalidFields() throws Exception {
        mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON).content("""
                {"name":" ","sku":"a b","categoryId":null,"initialQuantity":-1,"minStock":-2,
                 "costPrice":-1,"salePrice":1.234}
                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.name").exists())
                .andExpect(jsonPath("$.fieldErrors.sku").exists())
                .andExpect(jsonPath("$.fieldErrors.categoryId").exists())
                .andExpect(jsonPath("$.fieldErrors.initialQuantity").exists())
                .andExpect(jsonPath("$.fieldErrors.minStock").exists())
                .andExpect(jsonPath("$.fieldErrors.costPrice").exists())
                .andExpect(jsonPath("$.fieldErrors.salePrice").exists());
    }

    @Test
    void rejectsMissingRequiredNumbers() throws Exception {
        mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"X\",\"sku\":\"X-1\",\"categoryId\":" + categoryId + "}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.minStock").exists())
                .andExpect(jsonPath("$.fieldErrors.costPrice").exists())
                .andExpect(jsonPath("$.fieldErrors.salePrice").exists());
    }

    @Test
    void rejectsUnknownCategory() throws Exception {
        mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON)
                .content(json("Item", "IT-1", 999999, 0, 0, "1.00", "2.00")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value("A categoria informada não existe."));
    }

    @Test
    void keepsMonetaryValuesExactAndStoresThemAsCents() throws Exception {
        createProduct("Preciso", "PRE-1", 0, 0, "0.10", "19.99")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.costPrice").value(0.10))
                .andExpect(jsonPath("$.salePrice").value(19.99));

        Map<String, Object> row = jdbc.queryForMap(
                "SELECT cost_price_cents, sale_price_cents, typeof(cost_price_cents) AS t FROM product WHERE sku = 'PRE-1'");
        assertThat(row).containsEntry("cost_price_cents", 10).containsEntry("sale_price_cents", 1999)
                .containsEntry("t", "integer");
    }

    // ---------- consulta e edição ----------

    @Test
    void returnsNotFoundForUnknownProduct() throws Exception {
        mvc.perform(get("/api/products/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Produto não encontrado."));
    }

    @Test
    void updatesDetailsButNeverTheQuantity() throws Exception {
        long id = createAndGetId("Grampeador", "GRA-1", 7, 2, "10.00", "20.00");

        mvc.perform(put("/api/products/" + id).contentType(MediaType.APPLICATION_JSON)
                .content(json("Grampeador Pro", "gra-2", categoryId, null, 4, "11.50", "25.90")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Grampeador Pro"))
                .andExpect(jsonPath("$.sku").value("GRA-2"))
                .andExpect(jsonPath("$.minStock").value(4))
                .andExpect(jsonPath("$.costPrice").value(11.50))
                .andExpect(jsonPath("$.quantity").value(7));
    }

    @Test
    void rejectsQuantityChangeOnUpdate() throws Exception {
        long id = createAndGetId("Cola", "COL-1", 5, 1, "2.00", "4.00");

        mvc.perform(put("/api/products/" + id).contentType(MediaType.APPLICATION_JSON)
                .content(json("Cola", "COL-1", categoryId, 99, 1, "2.00", "4.00")))
                .andExpect(status().isUnprocessableEntity());

        assertThat(jdbc.queryForObject("SELECT quantity FROM product WHERE id = ?", Integer.class, id)).isEqualTo(5);
    }

    @Test
    void rejectsUpdateToSkuOfAnotherProduct() throws Exception {
        createProduct("A", "SKU-A", 0, 0, "1.00", "2.00").andExpect(status().isCreated());
        long id = createAndGetId("B", "SKU-B", 0, 0, "1.00", "2.00");

        mvc.perform(put("/api/products/" + id).contentType(MediaType.APPLICATION_JSON)
                .content(json("B", "sku-a", categoryId, null, 0, "1.00", "2.00")))
                .andExpect(status().isConflict());
    }

    @Test
    void allowsUpdateKeepingOwnSku() throws Exception {
        long id = createAndGetId("Fita", "FIT-1", 0, 0, "1.00", "2.00");

        mvc.perform(put("/api/products/" + id).contentType(MediaType.APPLICATION_JSON)
                .content(json("Fita Larga", "FIT-1", categoryId, null, 0, "1.00", "2.00")))
                .andExpect(status().isOk());
    }

    // ---------- situação e exclusão ----------

    @Test
    void inactivatesAndReactivatesProduct() throws Exception {
        long id = createAndGetId("Clipe", "CLI-1", 0, 0, "0.10", "0.20");

        mvc.perform(patch("/api/products/" + id + "/status").contentType(MediaType.APPLICATION_JSON)
                .content("{\"active\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
        mvc.perform(patch("/api/products/" + id + "/status").contentType(MediaType.APPLICATION_JSON)
                .content("{\"active\":true}"))
                .andExpect(jsonPath("$.active").value(true));
    }

    @Test
    void rejectsStatusChangeWithoutValue() throws Exception {
        long id = createAndGetId("Prego", "PRG-1", 0, 0, "0.10", "0.20");

        mvc.perform(patch("/api/products/" + id + "/status").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.active").exists());
    }

    @Test
    void deletesProductWithoutMovements() throws Exception {
        long id = createAndGetId("Descartável", "DES-1", 0, 0, "1.00", "2.00");

        mvc.perform(delete("/api/products/" + id)).andExpect(status().isNoContent());
        mvc.perform(get("/api/products/" + id)).andExpect(status().isNotFound());
    }

    @Test
    void refusesToDeleteProductWithMovements() throws Exception {
        long id = createAndGetId("Com histórico", "HIS-1", 4, 0, "1.00", "2.00");

        mvc.perform(delete("/api/products/" + id))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(
                        "Não é possível excluir o produto 'Com histórico': ele possui movimentações de estoque. "
                                + "Inative-o em vez de excluí-lo."));
        mvc.perform(get("/api/products/" + id)).andExpect(status().isOk());
    }

    // ---------- listagem, filtros e estoque baixo ----------

    @Test
    void listsProductsSortedByNameAndFiltersBySearch() throws Exception {
        createProduct("Zíper", "ZIP-1", 0, 0, "1.00", "2.00").andExpect(status().isCreated());
        createProduct("Agulha", "AGU-1", 0, 0, "1.00", "2.00").andExpect(status().isCreated());

        mvc.perform(get("/api/products"))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].name").value("Agulha"));
        mvc.perform(get("/api/products").param("search", "zip"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].sku").value("ZIP-1"));
        mvc.perform(get("/api/products").param("search", "nada"))
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void listsProductsInPortugueseAlphabeticalOrder() throws Exception {
        createProduct("Zíper", "ORD-1", 0, 0, "1.00", "2.00").andExpect(status().isCreated());
        createProduct("Água mineral", "ORD-2", 0, 0, "1.00", "2.00").andExpect(status().isCreated());
        createProduct("borracha", "ORD-3", 0, 0, "1.00", "2.00").andExpect(status().isCreated());

        // Por código de caractere, "Água" viria depois de "Zíper", e "borracha" (minúscula) iria para o fim.
        mvc.perform(get("/api/products"))
                .andExpect(jsonPath("$[0].name").value("Água mineral"))
                .andExpect(jsonPath("$[1].name").value("borracha"))
                .andExpect(jsonPath("$[2].name").value("Zíper"));
    }

    @Test
    void searchTreatsPercentAndUnderscoreAsLiteralCharacters() throws Exception {
        createProduct("Item", "ITEM-1", 0, 0, "1.00", "2.00").andExpect(status().isCreated());

        mvc.perform(get("/api/products").param("search", "%")).andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/api/products").param("search", "_")).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void filtersByCategoryAndActiveStatus() throws Exception {
        jdbc.update("INSERT INTO category (name, created_at) VALUES ('Outra', '2025-01-01 00:00:00.000')");
        long otherCategory = jdbc.queryForObject("SELECT id FROM category WHERE name = 'Outra'", Long.class);
        createProduct("Do Geral", "GER-1", 0, 0, "1.00", "2.00").andExpect(status().isCreated());
        mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON)
                .content(json("Da Outra", "OUT-1", otherCategory, 0, 0, "1.00", "2.00")))
                .andExpect(status().isCreated());
        long inactive = jdbc.queryForObject("SELECT id FROM product WHERE sku = 'OUT-1'", Long.class);
        mvc.perform(patch("/api/products/" + inactive + "/status").contentType(MediaType.APPLICATION_JSON)
                .content("{\"active\":false}")).andExpect(status().isOk());

        mvc.perform(get("/api/products").param("categoryId", String.valueOf(otherCategory)))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].sku").value("OUT-1"));
        mvc.perform(get("/api/products").param("active", "true"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].sku").value("GER-1"));
        mvc.perform(get("/api/products").param("active", "false"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].sku").value("OUT-1"));
    }

    @Test
    void lowStockIncludesQuantityEqualOrBelowMinimumOnly() throws Exception {
        createProduct("Abaixo", "LOW-1", 2, 5, "1.00", "2.00").andExpect(status().isCreated());
        createProduct("Igual", "LOW-2", 5, 5, "1.00", "2.00").andExpect(status().isCreated());
        createProduct("Acima", "LOW-3", 6, 5, "1.00", "2.00").andExpect(status().isCreated());

        mvc.perform(get("/api/products").param("lowStock", "true"))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].sku").value("LOW-1"))
                .andExpect(jsonPath("$[1].sku").value("LOW-2"));
        mvc.perform(get("/api/products").param("search", "LOW-3"))
                .andExpect(jsonPath("$[0].lowStock").value(false));
        mvc.perform(get("/api/products").param("search", "LOW-2"))
                .andExpect(jsonPath("$[0].lowStock").value(true));
    }

    @Test
    void inactiveProductsAreNotFlaggedAsLowStock() throws Exception {
        long id = createAndGetId("Parado", "INA-1", 0, 5, "1.00", "2.00");
        mvc.perform(patch("/api/products/" + id + "/status").contentType(MediaType.APPLICATION_JSON)
                .content("{\"active\":false}")).andExpect(status().isOk());

        mvc.perform(get("/api/products/" + id)).andExpect(jsonPath("$.lowStock").value(false));
        mvc.perform(get("/api/products").param("lowStock", "true")).andExpect(jsonPath("$", hasSize(0)));
    }

    // ---------- auxiliares ----------

    private ResultActions createProduct(String name, String sku, Integer initialQuantity, int minStock,
            String cost, String sale) throws Exception {
        return mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON)
                .content(json(name, sku, categoryId, initialQuantity, minStock, cost, sale)));
    }

    private long createAndGetId(String name, String sku, Integer initialQuantity, int minStock,
            String cost, String sale) throws Exception {
        createProduct(name, sku, initialQuantity, minStock, cost, sale).andExpect(status().isCreated());
        return jdbc.queryForObject("SELECT id FROM product WHERE sku = ?", Long.class, sku.trim().toUpperCase());
    }

    private static String json(String name, String sku, long categoryId, Integer initialQuantity, int minStock,
            String cost, String sale) {
        String quantity = initialQuantity == null ? "null" : initialQuantity.toString();
        return """
                {"name":"%s","sku":"%s","description":"desc","categoryId":%d,"initialQuantity":%s,
                 "minStock":%d,"costPrice":%s,"salePrice":%s}
                """.formatted(name, sku, categoryId, quantity, minStock, cost, sale);
    }
}
