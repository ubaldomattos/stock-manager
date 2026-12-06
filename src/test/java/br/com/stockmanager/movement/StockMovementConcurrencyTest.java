package br.com.stockmanager.movement;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import br.com.stockmanager.category.CategoryService;
import br.com.stockmanager.category.dto.CategoryRequest;
import br.com.stockmanager.common.exception.BusinessRuleException;
import br.com.stockmanager.movement.dto.MovementRequest;
import br.com.stockmanager.product.ProductService;
import br.com.stockmanager.product.dto.ProductRequest;

/**
 * Dispara movimentações simultâneas no mesmo produto e confere que o saldo final e o histórico
 * continuam coerentes. Não é @Transactional e usa um banco em memória próprio.
 */
@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = "spring.datasource.url="
        + "jdbc:sqlite:file:concurrency-test?mode=memory&cache=shared&foreign_keys=on&date_class=TEXT")
class StockMovementConcurrencyTest {

    @Autowired
    private StockMovementService movementService;

    @Autowired
    private ProductService productService;

    @Autowired
    private CategoryService categoryService;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void concurrentExitsNeverMakeStockNegative() throws Exception {
        long id = createProduct("CONC-1", 50);

        // 20 saídas de 5 unidades disputando 50 unidades: exatamente 10 devem ser aceitas.
        List<Callable<Boolean>> exits = IntStream.range(0, 20)
                .mapToObj(i -> (Callable<Boolean>) () -> {
                    try {
                        movementService.registerExit(request(id, 5));
                        return true;
                    } catch (BusinessRuleException insufficientBalance) {
                        return false;
                    }
                })
                .toList();

        List<Boolean> results = runConcurrently(exits);

        assertThat(results).filteredOn(accepted -> accepted).hasSize(10);
        assertThat(quantity(id)).isZero();
        assertThat(jdbc.queryForList(
                "SELECT balance_after FROM stock_movement WHERE product_id = ? AND type = 'OUT' ORDER BY id",
                Integer.class, id))
                .containsExactly(45, 40, 35, 30, 25, 20, 15, 10, 5, 0);
    }

    @Test
    void concurrentEntriesAndExitsKeepBalanceConsistent() throws Exception {
        long id = createProduct("CONC-2", 100);

        List<Callable<Boolean>> operations = new ArrayList<>();
        for (int i = 0; i < 25; i++) {
            operations.add(() -> movementService.registerEntry(request(id, 3)) != null);
            operations.add(() -> movementService.registerExit(request(id, 2)) != null);
        }

        runConcurrently(operations);

        // 100 + 25 × 3 − 25 × 2 = 125
        assertThat(quantity(id)).isEqualTo(125);

        // Nenhuma atualização perdida: cada saldo registrado é o anterior ± a quantidade movimentada.
        List<Map<String, Object>> history = jdbc.queryForList(
                "SELECT type, quantity, balance_after FROM stock_movement WHERE product_id = ? ORDER BY id", id);
        assertThat(history).hasSize(51);
        int expected = 0;
        for (Map<String, Object> movement : history) {
            int quantity = ((Number) movement.get("quantity")).intValue();
            expected += "IN".equals(movement.get("type")) ? quantity : -quantity;
            assertThat(((Number) movement.get("balance_after")).intValue()).isEqualTo(expected);
        }
        assertThat(expected).isEqualTo(125);
    }

    /** Libera todas as tarefas ao mesmo tempo para maximizar a disputa. */
    private static <T> List<T> runConcurrently(List<Callable<T>> tasks) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(tasks.size());
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<T>> futures = tasks.stream()
                    .map(task -> executor.submit(() -> {
                        start.await();
                        return task.call();
                    }))
                    .toList();
            start.countDown();
            List<T> results = new ArrayList<>();
            for (Future<T> future : futures) {
                results.add(future.get(60, TimeUnit.SECONDS));
            }
            return results;
        } finally {
            executor.shutdownNow();
        }
    }

    private long createProduct(String sku, int quantity) {
        long categoryId = categoryService.create(new CategoryRequest("Categoria " + sku)).id();
        return productService.create(new ProductRequest("Produto " + sku, sku, null, categoryId, quantity, 0,
                new BigDecimal("1.00"), new BigDecimal("2.00"))).id();
    }

    private static MovementRequest request(long productId, int quantity) {
        return new MovementRequest(productId, quantity, LocalDate.now(), null);
    }

    private int quantity(long productId) {
        return jdbc.queryForObject("SELECT quantity FROM product WHERE id = ?", Integer.class, productId);
    }
}
