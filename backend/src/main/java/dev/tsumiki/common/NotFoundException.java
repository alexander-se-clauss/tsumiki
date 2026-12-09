package dev.tsumiki.common;

/** A resource does not exist or is not visible to the actor (answered with 404). */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }
}
