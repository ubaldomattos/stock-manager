package br.com.stockmanager.dashboard;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.stockmanager.category.CategoryRepository;
import br.com.stockmanager.dashboard.dto.DashboardResponse;
import br.com.stockmanager.movement.StockMovementService;
import br.com.stockmanager.product.ProductRepository;
import br.com.stockmanager.product.ProductService;
import br.com.stockmanager.product.StockCost;
import br.com.stockmanager.product.dto.ProductResponse;

/** Indicadores do painel. Produtos inativos ficam fora de todos os números. */
@Service
public class DashboardService {

    static final int LOW_STOCK_LIMIT = 10;
    static final int RECENT_MOVEMENTS_LIMIT = 10;

    private final ProductRepository products;
    private final CategoryRepository categories;
    private final ProductService productService;
    private final StockMovementService movementService;

    public DashboardService(ProductRepository products, CategoryRepository categories,
            ProductService productService, StockMovementService movementService) {
        this.products = products;
        this.categories = categories;
        this.productService = productService;
        this.movementService = movementService;
    }

    @Transactional(readOnly = true)
    public DashboardResponse summary() {
        List<ProductResponse> lowStock = productService.findLowStock();
        return new DashboardResponse(
                products.countByActiveTrue(),
                categories.count(),
                stockValue(),
                lowStock.size(),
                lowStock.stream().limit(LOW_STOCK_LIMIT).toList(),
                movementService.recent(RECENT_MOVEMENTS_LIMIT));
    }

    /**
     * Calculado em Java com BigDecimal, e não com SUM no banco: no SQLite, o produto de dois
     * inteiros grandes pode estourar e virar ponto flutuante sem aviso.
     */
    private BigDecimal stockValue() {
        return products.findActiveStockCosts().stream()
                .map(StockCost::total)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2);
    }
}
