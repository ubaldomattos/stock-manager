package br.com.stockmanager.product.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * Dados de cadastro e edição de produto.
 * {@code initialQuantity} só vale no cadastro; depois disso o saldo muda apenas por movimentações.
 */
public record ProductRequest(
        @NotBlank(message = "O nome é obrigatório.")
        @Size(max = 150, message = "O nome deve ter no máximo 150 caracteres.")
        String name,

        @NotBlank(message = "O SKU é obrigatório.")
        @Size(max = 50, message = "O SKU deve ter no máximo 50 caracteres.")
        // Espaços nas pontas são aceitos porque o serviço os remove; espaços internos não.
        @Pattern(regexp = "^\\s*[A-Za-z0-9._/-]*\\s*$",
                message = "O SKU deve conter apenas letras, números, ponto, hífen, barra ou sublinhado.")
        String sku,

        @Size(max = 500, message = "A descrição deve ter no máximo 500 caracteres.")
        String description,

        @NotNull(message = "A categoria é obrigatória.")
        Long categoryId,

        @PositiveOrZero(message = "A quantidade inicial não pode ser negativa.")
        @Max(value = 999_999_999, message = "A quantidade inicial é muito grande.")
        Integer initialQuantity,

        @NotNull(message = "O estoque mínimo é obrigatório.")
        @PositiveOrZero(message = "O estoque mínimo não pode ser negativo.")
        @Max(value = 999_999_999, message = "O estoque mínimo é muito grande.")
        Integer minStock,

        @NotNull(message = "O preço de custo é obrigatório.")
        @DecimalMin(value = "0.00", message = "O preço de custo não pode ser negativo.")
        @Digits(integer = 10, fraction = 2, message = "O preço de custo deve ter no máximo 2 casas decimais.")
        BigDecimal costPrice,

        @NotNull(message = "O preço de venda é obrigatório.")
        @DecimalMin(value = "0.00", message = "O preço de venda não pode ser negativo.")
        @Digits(integer = 10, fraction = 2, message = "O preço de venda deve ter no máximo 2 casas decimais.")
        BigDecimal salePrice) {
}
