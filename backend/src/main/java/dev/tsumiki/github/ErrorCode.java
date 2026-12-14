package dev.tsumiki.github;

/** Sanitized category of a failed GitHub access; never carries upstream details. */
public enum ErrorCode {
    /** GitHub rejected the token. */
    CREDENTIALS,
    /** The repository is not visible to the token, or a required read permission is missing. */
    ACCESS,
    RATE_LIMIT,
    NETWORK,
    /** GitHub answered with a server error or an unexpected response. */
    UPSTREAM,
    /** The encryption key is missing or invalid, or the stored token cannot be decrypted. */
    KEY,
    /** The repository has another GitHub ID than the connection. */
    IDENTITY
}
