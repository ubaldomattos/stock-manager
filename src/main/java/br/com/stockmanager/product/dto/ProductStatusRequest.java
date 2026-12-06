package br.com.stockmanager.product.dto;

import jakarta.validation.constraints.NotNull;

public record ProductStatusRequest(@NotNull(message = "Informe se o produto está ativo.") Boolean active) {
}
