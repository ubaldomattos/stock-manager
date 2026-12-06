package br.com.stockmanager.movement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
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
class MovementApiTest {

    private static final String TODAY = LocalDate.now().toString();

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    private long categoryId;
    private long productId;

    /** Produto "Parafuso" com saldo inicial 10 e estoque mínimo 2. */
    @BeforeEach
    void setUp() throws Exception {
        jdbc.update("INSERT INTO category (name, created_at) VALUES ('Movimentos', '2025-01-01 00:00:00.000')");
        categoryId = jdbc.queryForObject("SELECT id FROM category WHERE name = 'Movimentos'", Long.class);
        productId = createProduct("Parafuso", "PAR-1", 10, 2);
    }

    // ---------- entradas e saídas ----------

    @Test
    void entryIncreasesBalanceAndRecordsMovement() throws Exception {
        entry(productId, 5, TODAY, "Compra NF 123")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("IN"))
                .andExpect(jsonPath("$.quantity").value(5))
                .andExpect(jsonPath("$.balanceAfter").value(15))
                .andExpect(jsonPath("$.productName").value("Parafuso"))
                .andExpect(jsonPath("$.productSku").value("PAR-1"))
                .andExpect(jsonPath("$.note").value("Compra NF 123"))
                .andExpect(jsonPath("$.reversed").value(false));

        assertThat(quantity(productId)).isEqualTo(15);
        assertThat(movementCount(productId)).isEqualTo(2);
    }

    @Test
    void exitDecreasesBalance() throws Exception {
        exit(productId, 4, TODAY, "Venda balcão")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("OUT"))
                .andExpect(jsonPath("$.balanceAfter").value(6));

        assertThat(quantity(productId)).isEqualTo(6);
    }

    @Test
    void exitOfEntireBalanceLeavesZeroAndTriggersLowStock() throws Exception {
        exit(productId, 10, TODAY, null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.balanceAfter").value(0));

        mvc.perform(get("/api/products/" + productId))
                .andExpect(jsonPath("$.quantity").value(0))
                .andExpect(jsonPath("$.lowStock").value(true));
    }

    @Test
    void exitGreaterThanBalanceIsRejectedAndChangesNothing() throws Exception {
        exit(productId, 11, TODAY, null)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value("Saldo insuficiente para 'Parafuso': disponível 10, solicitado 11."));

        assertThat(quantity(productId)).isEqualTo(10);
        assertThat(movementCount(productId)).isEqualTo(1);
    }

    @Test
    void recordsBalanceAfterEachMovement() throws Exception {
        entry(productId, 5, TODAY, null).andExpect(status().isCreated());
        exit(productId, 3, TODAY, null).andExpect(status().isCreated());
        entry(productId, 1, TODAY, null).andExpect(status().isCreated());

        assertThat(jdbc.queryForList("SELECT balance_after FROM stock_movement WHERE product_id = ? ORDER BY id",
                Integer.class, productId)).containsExactly(10, 15, 12, 13);
    }

    // ---------- validações ----------

    @Test
    void rejectsZeroAndNegativeQuantities() throws Exception {
        entry(productId, 0, TODAY, null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.quantity")
                        .value("A quantidade deve ser um número inteiro maior que zero."));
        exit(productId, -3, TODAY, null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.quantity").exists());
    }

    @Test
    void rejectsFractionalQuantity() throws Exception {
        mvc.perform(post("/api/movements/entries").contentType(MediaType.APPLICATION_JSON)
                .content("{\"productId\":" + productId + ",\"quantity\":1.5,\"movementDate\":\"" + TODAY + "\"}"))
                .andExpect(status().isBadRequest());

        assertThat(quantity(productId)).isEqualTo(10);
    }

    @Test
    void rejectsFutureDate() throws Exception {
        entry(productId, 1, LocalDate.now().plusDays(1).toString(), null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.movementDate").value("A data da movimentação não pode ser futura."));
    }

    @Test
    void acceptsRetroactiveDateAndKeepsRealRegistrationTime() throws Exception {
        entry(productId, 1, "2024-01-15", null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.movementDate").value("2024-01-15"))
                .andExpect(jsonPath("$.createdAt").value(org.hamcrest.Matchers.startsWith(TODAY)));
    }

    @Test
    void rejectsMissingRequiredFields() throws Exception {
        mvc.perform(post("/api/movements/exits").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.productId").exists())
                .andExpect(jsonPath("$.fieldErrors.quantity").exists())
                .andExpect(jsonPath("$.fieldErrors.movementDate").exists());
    }

    @Test
    void rejectsUnknownProduct() throws Exception {
        entry(999999, 1, TODAY, null)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Produto não encontrado."));
    }

    @Test
    void rejectsMovementsOnInactiveProduct() throws Exception {
        mvc.perform(patch("/api/products/" + productId + "/status").contentType(MediaType.APPLICATION_JSON)
                .content("{\"active\":false}")).andExpect(status().isOk());

        entry(productId, 1, TODAY, null)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message")
                        .value("O produto 'Parafuso' está inativo e não pode receber movimentações."));
        exit(productId, 1, TODAY, null).andExpect(status().isUnprocessableEntity());
        assertThat(quantity(productId)).isEqualTo(10);
    }

    // ---------- estorno ----------

    @Test
    void reversalOfEntryCreatesCompensatingExit() throws Exception {
        entry(productId, 5, TODAY, null).andExpect(status().isCreated());
        long entryId = lastMovementId();

        mvc.perform(post("/api/movements/" + entryId + "/reversal").contentType(MediaType.APPLICATION_JSON)
                .content("{\"note\":\"Lançado em duplicidade\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("OUT"))
                .andExpect(jsonPath("$.quantity").value(5))
                .andExpect(jsonPath("$.balanceAfter").value(10))
                .andExpect(jsonPath("$.reversesId").value(entryId))
                .andExpect(jsonPath("$.note").value("Estorno da movimentação #" + entryId + " - Lançado em duplicidade"));

        mvc.perform(get("/api/movements/" + entryId)).andExpect(jsonPath("$.reversed").value(true));
        assertThat(quantity(productId)).isEqualTo(10);
    }

    @Test
    void reversalOfExitReturnsStock() throws Exception {
        exit(productId, 4, TODAY, null).andExpect(status().isCreated());

        mvc.perform(post("/api/movements/" + lastMovementId() + "/reversal"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("IN"))
                .andExpect(jsonPath("$.balanceAfter").value(10));
    }

    @Test
    void cannotReverseSameMovementTwice() throws Exception {
        entry(productId, 5, TODAY, null).andExpect(status().isCreated());
        long entryId = lastMovementId();
        mvc.perform(post("/api/movements/" + entryId + "/reversal")).andExpect(status().isCreated());

        mvc.perform(post("/api/movements/" + entryId + "/reversal"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Esta movimentação já foi estornada."));
        assertThat(quantity(productId)).isEqualTo(10);
    }

    @Test
    void cannotReverseAReversal() throws Exception {
        entry(productId, 5, TODAY, null).andExpect(status().isCreated());
        mvc.perform(post("/api/movements/" + lastMovementId() + "/reversal")).andExpect(status().isCreated());

        mvc.perform(post("/api/movements/" + lastMovementId() + "/reversal"))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void reversalOfEntryFailsWhenStockWasAlreadyConsumed() throws Exception {
        entry(productId, 5, TODAY, null).andExpect(status().isCreated());
        long entryId = lastMovementId();
        exit(productId, 12, TODAY, null).andExpect(status().isCreated());

        mvc.perform(post("/api/movements/" + entryId + "/reversal"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value("Saldo insuficiente para 'Parafuso': disponível 3, solicitado 5."));
        assertThat(quantity(productId)).isEqualTo(3);
    }

    @Test
    void reversalOfUnknownMovementReturnsNotFound() throws Exception {
        mvc.perform(post("/api/movements/999999/reversal"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Movimentação não encontrada."));
    }

    // ---------- histórico ----------

    @Test
    void historyFiltersByProductTypeAndPeriod() throws Exception {
        long other = createProduct("Porca", "POR-1", 0, 0);
        entry(productId, 5, "2024-01-10", null).andExpect(status().isCreated());
        exit(productId, 2, "2024-02-10", null).andExpect(status().isCreated());
        entry(other, 7, "2024-02-15", null).andExpect(status().isCreated());

        history("productId", String.valueOf(productId)).andExpect(jsonPath("$.totalElements").value(3));
        history("productId", String.valueOf(other)).andExpect(jsonPath("$.totalElements").value(1));
        history("type", "OUT")
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].movementDate").value("2024-02-10"));
        history("from", "2024-02-01", "to", "2024-02-28").andExpect(jsonPath("$.totalElements").value(2));
        history("from", "2024-01-10", "to", "2024-01-10").andExpect(jsonPath("$.totalElements").value(1));
        history("productId", String.valueOf(productId), "type", "IN", "from", "2024-01-01", "to", "2024-12-31")
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].quantity").value(5));
    }

    @Test
    void historyIsSortedByMovementDateDescendingAndPaginated() throws Exception {
        entry(productId, 1, "2024-03-01", null).andExpect(status().isCreated());
        entry(productId, 2, "2024-05-01", null).andExpect(status().isCreated());

        history("size", "2")
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.content[0].movementDate").value(TODAY))
                .andExpect(jsonPath("$.content[1].movementDate").value("2024-05-01"));
        history("size", "2", "page", "1")
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].movementDate").value("2024-03-01"));
    }

    @Test
    void historyMarksReversedMovements() throws Exception {
        entry(productId, 5, TODAY, null).andExpect(status().isCreated());
        long entryId = lastMovementId();
        mvc.perform(post("/api/movements/" + entryId + "/reversal")).andExpect(status().isCreated());

        history("type", "IN", "productId", String.valueOf(productId))
                .andExpect(jsonPath("$.content[?(@.id == " + entryId + ")].reversed").value(true));
    }

    @Test
    void rejectsInvalidPeriodAndType() throws Exception {
        history("from", "2024-02-01", "to", "2024-01-01")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value("A data inicial não pode ser posterior à data final."));
        history("type", "XYZ").andExpect(status().isBadRequest());
        history("from", "01/02/2024").andExpect(status().isBadRequest());
    }

    // ---------- imutabilidade e integridade ----------

    @Test
    void movementsCannotBeEditedOrDeletedThroughApi() throws Exception {
        long id = lastMovementId();

        mvc.perform(put("/api/movements/" + id).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isMethodNotAllowed());
        mvc.perform(delete("/api/movements/" + id)).andExpect(status().isMethodNotAllowed());
    }

    @Test
    void databaseRejectsUpdateAndDeleteOfMovements() {
        assertThatThrownBy(() -> jdbc.update("UPDATE stock_movement SET quantity = 99 WHERE product_id = ?", productId))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("não podem ser alteradas");
        assertThatThrownBy(() -> jdbc.update("DELETE FROM stock_movement WHERE product_id = ?", productId))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("não podem ser excluídas");
    }

    @Test
    void databaseRejectsNegativeStockEvenOutsideTheService() {
        assertThatThrownBy(() -> jdbc.update("UPDATE product SET quantity = -1 WHERE id = ?", productId))
                .isInstanceOf(DataAccessException.class);
        assertThat(quantity(productId)).isEqualTo(10);
    }

    // ---------- auxiliares ----------

    private long createProduct(String name, String sku, int initialQuantity, int minStock) throws Exception {
        mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON).content("""
                {"name":"%s","sku":"%s","categoryId":%d,"initialQuantity":%d,"minStock":%d,
                 "costPrice":1.00,"salePrice":2.00}
                """.formatted(name, sku, categoryId, initialQuantity, minStock)))
                .andExpect(status().isCreated());
        return jdbc.queryForObject("SELECT id FROM product WHERE sku = ?", Long.class, sku);
    }

    private ResultActions entry(long product, int quantity, String date, String note) throws Exception {
        return mvc.perform(post("/api/movements/entries").contentType(MediaType.APPLICATION_JSON)
                .content(movementJson(product, quantity, date, note)));
    }

    private ResultActions exit(long product, int quantity, String date, String note) throws Exception {
        return mvc.perform(post("/api/movements/exits").contentType(MediaType.APPLICATION_JSON)
                .content(movementJson(product, quantity, date, note)));
    }

    private ResultActions history(String... params) throws Exception {
        var request = get("/api/movements");
        for (int i = 0; i < params.length; i += 2) {
            request.param(params[i], params[i + 1]);
        }
        return mvc.perform(request);
    }

    private static String movementJson(long product, int quantity, String date, String note) {
        String noteJson = note == null ? "null" : "\"" + note + "\"";
        return """
                {"productId":%d,"quantity":%d,"movementDate":"%s","note":%s}
                """.formatted(product, quantity, date, noteJson);
    }

    private int quantity(long product) {
        return jdbc.queryForObject("SELECT quantity FROM product WHERE id = ?", Integer.class, product);
    }

    private int movementCount(long product) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM stock_movement WHERE product_id = ?", Integer.class, product);
    }

    private long lastMovementId() {
        return jdbc.queryForObject("SELECT MAX(id) FROM stock_movement", Long.class);
    }
}
