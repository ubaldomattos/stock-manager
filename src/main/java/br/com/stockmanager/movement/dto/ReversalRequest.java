package br.com.stockmanager.movement.dto;

import jakarta.validation.constraints.Size;

/** Motivo opcional do estorno. */
public record ReversalRequest(
        @Size(max = 500, message = "A observação deve ter no máximo 500 caracteres.")
        String note) {
}
