package br.com.stockmanager.common.persistence;

import java.math.BigDecimal;
import java.math.RoundingMode;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * Guarda valores monetários como centavos inteiros no banco e os devolve como BigDecimal com 2 casas.
 * Evita o tipo REAL do SQLite, que usa ponto flutuante e perde precisão.
 */
@Converter
public class MoneyConverter implements AttributeConverter<BigDecimal, Long> {

    @Override
    public Long convertToDatabaseColumn(BigDecimal value) {
        if (value == null) {
            return null;
        }
        // A API já limita a 2 casas decimais; o arredondamento aqui só protege chamadas internas.
        return value.setScale(2, RoundingMode.HALF_UP).movePointRight(2).longValueExact();
    }

    @Override
    public BigDecimal convertToEntityAttribute(Long cents) {
        return cents == null ? null : BigDecimal.valueOf(cents, 2);
    }
}
