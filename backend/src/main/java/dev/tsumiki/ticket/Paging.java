package dev.tsumiki.ticket;

import dev.tsumiki.common.ValidationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

/** Validates the {@code page} and {@code size} of the paged lists. */
final class Paging {

    private static final int MAX_SIZE = 200;

    private Paging() {
    }

    static PageRequest of(int page, int size, Sort sort) {
        if (page < 0) {
            throw new ValidationException("page", "must not be negative");
        }
        if (size < 1 || size > MAX_SIZE) {
            throw new ValidationException("size", "must be between 1 and " + MAX_SIZE);
        }
        return PageRequest.of(page, size, sort);
    }
}
