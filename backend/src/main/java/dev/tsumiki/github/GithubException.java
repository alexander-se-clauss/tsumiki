package dev.tsumiki.github;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * A failed GitHub access or credential operation. The message is the code only, never upstream
 * content. {@code retryAt} is GitHub's deadline for a rate limit, if it sent one.
 */
class GithubException extends RuntimeException {

    private final ErrorCode code;
    private final @Nullable Instant retryAt;

    GithubException(ErrorCode code) {
        this(code, null);
    }

    GithubException(ErrorCode code, @Nullable Instant retryAt) {
        super(code.name());
        this.code = code;
        this.retryAt = retryAt;
    }

    ErrorCode code() {
        return code;
    }

    @Nullable Instant retryAt() {
        return retryAt;
    }
}
