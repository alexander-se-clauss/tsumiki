package dev.tsumiki.common;

/** The request violates a business rule (answered with 400). */
public class ValidationException extends RuntimeException {

    public ValidationException(String message) {
        super(message);
    }
}
