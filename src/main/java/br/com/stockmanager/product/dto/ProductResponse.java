package br.com.stockmanager.product.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import br.com.stockmanager.product.Product;

public record ProductResponse(
        Long id,
        String name,
        String sku,
        String description,
        Long categoryId,
        String categoryName,
        int quantity,
        int minStock,
        BigDecimal costPrice,
        BigDecimal salePrice,
        boolean active,
        boolean lowStock,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {

    public static ProductResponse from(Product product) {
        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getSku(),
                product.getDescription(),
                product.getCategory().getId(),
                product.getCategory().getName(),
                product.getQuantity(),
                product.getMinStock(),
                product.getCostPrice(),
                product.getSalePrice(),
                product.isActive(),
                product.isLowStock(),
                product.getCreatedAt(),
                product.getUpdatedAt());
    }
}
