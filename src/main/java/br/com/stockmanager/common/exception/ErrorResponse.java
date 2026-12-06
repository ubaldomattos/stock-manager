package br.com.stockmanager.common.exception;

import java.util.Map;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Formato único de erro devolvido pela API.
 *
 * @param status      código HTTP
 * @param message     mensagem em português, própria para exibição ao usuário
 * @param fieldErrors erros por campo (apenas em falhas de validação)
 */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record ErrorResponse(int status, String message, Map<String, String> fieldErrors) {

    public static ErrorResponse of(int status, String message) {
        return new ErrorResponse(status, message, null);
    }
}
