package br.com.stockmanager.common.exception;

/** Requisição válida em formato, mas que viola uma regra de negócio (HTTP 422). */
public class BusinessRuleException extends RuntimeException {

    public BusinessRuleException(String message) {
        super(message);
    }
}
