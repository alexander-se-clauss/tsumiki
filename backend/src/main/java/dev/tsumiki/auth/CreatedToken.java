package dev.tsumiki.auth;

/** A newly created token. {@code token} is the secret; it is returned only once and never stored. */
public record CreatedToken(String token, TokenView view) {
}
