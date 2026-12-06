package br.com.stockmanager.movement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import br.com.stockmanager.category.CategoryService;
import br.com.stockmanager.category.dto.CategoryRequest;
import br.com.stockmanager.movement.dto.MovementRequest;
import br.com.stockmanager.product.ProductService;
import br.com.stockmanager.product.dto.ProductRequest;

/**
 * Prova que saldo e movimentação são gravados na mesma transação.
 *
 * <p>Um trigger de teste faz o INSERT da movimentação falhar depois que o UPDATE do saldo já foi
 * executado. Se a transação não fosse única, o saldo ficaria alterado sem movimentação.
 * A classe não é @Transactional (cada chamada ao serviço faz commit de verdade) e usa um banco
 * em memória próprio, para não deixar dados nos demais testes.
 */
@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = "spring.datasource.url="
        + "jdbc:sqlite:file:atomicity-test?mode=memory&cache=shared&foreign_keys=on&date_class=TEXT")
class StockMovementAtomicityTest {

    private static final String FAILING_NOTE = "FALHA SIMULADA";

    @Autowired
    private StockMovementService movementService;

    @Autowired
    private ProductService productService;

    @Autowired
    private CategoryService categoryService;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void installFailingTrigger() {
        jdbc.execute("""
                CREATE TRIGGER IF NOT EXISTS trg_test_fail_insert BEFORE INSERT ON stock_movement
                WHEN NEW.note = '%s'
                BEGIN SELECT RAISE(ABORT, 'Falha simulada ao gravar movimentação'); END
                """.formatted(FAILING_NOTE));
    }

    @AfterEach
    void removeFailingTrigger() {
        jdbc.execute("DROP TRIGGER IF EXISTS trg_test_fail_insert");
    }

    @Test
    void entryIsRolledBackWhenMovementCannotBeRecorded() {
        long id = createProduct("ATOM-1", 10);

        assertThatThrownBy(() -> movementService.registerEntry(request(id, 5, FAILING_NOTE)))
                .isInstanceOf(DataAccessException.class);

        assertThat(quantity(id)).isEqualTo(10);
        assertThat(movementCount(id)).isEqualTo(1);
    }

    @Test
    void exitIsRolledBackWhenMovementCannotBeRecorded() {
        long id = createProduct("ATOM-2", 10);

        assertThatThrownBy(() -> movementService.registerExit(request(id, 4, FAILING_NOTE)))
                .isInstanceOf(DataAccessException.class);

        assertThat(quantity(id)).isEqualTo(10);
        assertThat(movementCount(id)).isEqualTo(1);
    }

    @Test
    void successfulMovementCommitsBalanceAndRecordTogether() {
        long id = createProduct("ATOM-3", 10);

        movementService.registerExit(request(id, 4, "ok"));

        assertThat(quantity(id)).isEqualTo(6);
        assertThat(movementCount(id)).isEqualTo(2);
    }

    private long createProduct(String sku, int quantity) {
        long categoryId = categoryService.create(new CategoryRequest("Categoria " + sku)).id();
        return productService.create(new ProductRequest("Produto " + sku, sku, null, categoryId, quantity, 0,
                new BigDecimal("1.00"), new BigDecimal("2.00"))).id();
    }

    private static MovementRequest request(long productId, int quantity, String note) {
        return new MovementRequest(productId, quantity, LocalDate.now(), note);
    }

    private int quantity(long productId) {
        return jdbc.queryForObject("SELECT quantity FROM product WHERE id = ?", Integer.class, productId);
    }

    private int movementCount(long productId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM stock_movement WHERE product_id = ?", Integer.class,
                productId);
    }
}
