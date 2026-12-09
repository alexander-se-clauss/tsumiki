package dev.tsumiki.common;

/** The actor may see the resource but not perform the action (answered with 403). */
public class ForbiddenException extends RuntimeException {

    public ForbiddenException(String message) {
        super(message);
    }
}
