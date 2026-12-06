package br.com.stockmanager.common.exception;

/** A operação conflita com o estado atual dos dados, como duplicidade ou vínculo existente (HTTP 409). */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
