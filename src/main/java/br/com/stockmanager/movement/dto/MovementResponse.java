package br.com.stockmanager.movement.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

import br.com.stockmanager.movement.MovementType;
import br.com.stockmanager.movement.StockMovement;

/**
 * @param reversesId id da movimentação que esta estorna (nulo se não for estorno)
 * @param reversed   indica se esta movimentação já foi estornada por outra
 */
public record MovementResponse(
        Long id,
        Long productId,
        String productName,
        String productSku,
        MovementType type,
        int quantity,
        int balanceAfter,
        LocalDate movementDate,
        LocalDateTime createdAt,
        String note,
        Long reversesId,
        boolean reversed) {

    public static MovementResponse from(StockMovement movement, boolean reversed) {
        return new MovementResponse(
                movement.getId(),
                movement.getProduct().getId(),
                movement.getProduct().getName(),
                movement.getProduct().getSku(),
                movement.getType(),
                movement.getQuantity(),
                movement.getBalanceAfter(),
                movement.getMovementDate(),
                movement.getCreatedAt(),
                movement.getNote(),
                movement.getReversesId(),
                reversed);
    }
}
