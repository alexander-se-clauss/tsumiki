package dev.tsumiki.ticket;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * List filters, all optional and combined with AND; bound directly from the query parameters.
 * {@code status} is repeatable; {@code assignee}: user id, {@code me} or {@code none};
 * {@code epic}: ticket key or {@code none}; {@code sprint}: sprint id, {@code backlog} or
 * {@code active}; {@code sort}: {@code order} (default), {@code updated} or {@code priority}.
 * Paging defaults to page 0 with 50 items. The defaults are applied here, so every adapter gets
 * them; {@code @Schema} only documents them in the OpenAPI document.
 */
public record TicketFilter(
        TicketType type,
        List<TicketStatus> status,
        String assignee,
        String epic,
        String sprint,
        String q,
        @Schema(defaultValue = "order") String sort,
        @Schema(defaultValue = "0") Integer page,
        @Schema(defaultValue = "50") Integer size) {

    public TicketFilter {
        sort = sort == null ? "order" : sort;
        page = page == null ? 0 : page;
        size = size == null ? 50 : size;
    }
}
