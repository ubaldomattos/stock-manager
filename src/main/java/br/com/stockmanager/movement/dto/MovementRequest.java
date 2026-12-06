package br.com.stockmanager.movement.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Dados de uma entrada ou saída de estoque. */
public record MovementRequest(
        @NotNull(message = "O produto é obrigatório.")
        Long productId,

        @NotNull(message = "A quantidade é obrigatória.")
        @Positive(message = "A quantidade deve ser um número inteiro maior que zero.")
        @Max(value = 999_999_999, message = "A quantidade é muito grande.")
        Integer quantity,

        @NotNull(message = "A data da movimentação é obrigatória.")
        @PastOrPresent(message = "A data da movimentação não pode ser futura.")
        LocalDate movementDate,

        @Size(max = 500, message = "A observação deve ter no máximo 500 caracteres.")
        String note) {
}
