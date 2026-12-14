package dev.tsumiki.github;

/** A failed GitHub access or credential operation. The message is the code only, never upstream content. */
class GithubException extends RuntimeException {

    private final ErrorCode code;

    GithubException(ErrorCode code) {
        super(code.name());
        this.code = code;
    }

    ErrorCode code() {
        return code;
    }
}
