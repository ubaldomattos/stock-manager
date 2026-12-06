package br.com.stockmanager.report.dto;

import java.math.BigDecimal;

/**
 * Posição de estoque de uma categoria, considerando apenas produtos ativos.
 *
 * @param stockValue soma de saldo × preço de custo
 */
public record CategoryStockResponse(
        Long categoryId,
        String categoryName,
        long activeProducts,
        long totalUnits,
        BigDecimal stockValue) {
}
