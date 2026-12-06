package br.com.stockmanager.movement.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Totais de movimentação de um produto em um período.
 *
 * @param currentQuantity saldo atual do produto (independente do período filtrado)
 */
public record MovementSummaryResponse(
        Long productId,
        String productName,
        String productSku,
        String categoryName,
        long totalIn,
        long totalOut,
        long movementCount,
        int currentQuantity) {

    /** Variação líquida do saldo no período: entradas menos saídas. */
    @JsonProperty("net")
    public long net() {
        return totalIn - totalOut;
    }
}
