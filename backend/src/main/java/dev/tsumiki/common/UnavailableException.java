package dev.tsumiki.common;

/** A required external resource is missing or not reachable right now (answered with 503). */
public class UnavailableException extends RuntimeException {

    public UnavailableException(String message) {
        super(message);
    }
}
