package br.com.stockmanager.product;

import java.math.BigDecimal;

/** Projeção de saldo e custo unitário, usada no cálculo do valor do estoque. */
public record StockCost(int quantity, BigDecimal costPrice) {

    public BigDecimal total() {
        return costPrice.multiply(BigDecimal.valueOf(quantity));
    }
}
