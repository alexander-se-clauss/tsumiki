package dev.tsumiki.common;

/**
 * The request violates a business rule (answered with 400). If the rule concerns one input
 * field, {@link #field()} names it and the response lists the message under {@code errors}.
 */
public class ValidationException extends RuntimeException {

    private final String field;

    public ValidationException(String message) {
        this(null, message);
    }

    public ValidationException(String field, String message) {
        super(message);
        this.field = field;
    }

    /** The offending input field, or {@code null} if the rule is not about a single field. */
    public String field() {
        return field;
    }
}
