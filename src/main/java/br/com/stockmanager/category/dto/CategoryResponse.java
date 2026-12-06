package br.com.stockmanager.category.dto;

import java.time.LocalDateTime;

import br.com.stockmanager.category.Category;

public record CategoryResponse(Long id, String name, LocalDateTime createdAt) {

    public static CategoryResponse from(Category category) {
        return new CategoryResponse(category.getId(), category.getName(), category.getCreatedAt());
    }
}
