package br.com.stockmanager.dashboard.dto;

import java.math.BigDecimal;
import java.util.List;

import br.com.stockmanager.movement.dto.MovementResponse;
import br.com.stockmanager.product.dto.ProductResponse;

/**
 * @param stockValue       soma de saldo × preço de custo dos produtos ativos
 * @param lowStockCount    total de produtos ativos com saldo igual ou inferior ao mínimo
 * @param lowStockProducts os primeiros produtos com estoque baixo, mais críticos primeiro
 */
public record DashboardResponse(
        long activeProducts,
        long categories,
        BigDecimal stockValue,
        long lowStockCount,
        List<ProductResponse> lowStockProducts,
        List<MovementResponse> recentMovements) {
}
