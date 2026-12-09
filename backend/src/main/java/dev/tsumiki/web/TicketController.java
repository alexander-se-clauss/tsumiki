package dev.tsumiki.web;

import dev.tsumiki.common.Actor;
import dev.tsumiki.common.PageView;
import dev.tsumiki.ticket.CreateTicketCommand;
import dev.tsumiki.ticket.MoveTicketCommand;
import dev.tsumiki.ticket.TicketDetail;
import dev.tsumiki.ticket.TicketFilter;
import dev.tsumiki.ticket.TicketService;
import dev.tsumiki.ticket.TicketStatus;
import dev.tsumiki.ticket.TicketSummary;
import dev.tsumiki.ticket.UpdateTicketCommand;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
class TicketController {

    private final TicketService ticketService;

    @GetMapping("/projects/{key}/tickets")
    PageView<TicketSummary> listTickets(@AuthenticationPrincipal Actor actor, @PathVariable String key,
            @ParameterObject TicketFilter filter) {
        return ticketService.list(actor, key, filter);
    }

    @PostMapping("/projects/{key}/tickets")
    @ResponseStatus(HttpStatus.CREATED)
    TicketDetail createTicket(@AuthenticationPrincipal Actor actor, @PathVariable String key,
            @Valid @RequestBody CreateTicketCommand body) {
        return ticketService.create(actor, key, body);
    }

    @GetMapping("/projects/{key}/epics")
    List<TicketDetail> listEpics(@AuthenticationPrincipal Actor actor, @PathVariable String key) {
        return ticketService.epics(actor, key);
    }

    @GetMapping("/tickets/{ticketKey}")
    TicketDetail getTicket(@AuthenticationPrincipal Actor actor, @PathVariable String ticketKey) {
        return ticketService.get(actor, ticketKey);
    }

    @PatchMapping("/tickets/{ticketKey}")
    TicketDetail updateTicket(@AuthenticationPrincipal Actor actor, @PathVariable String ticketKey,
            @Valid @RequestBody UpdateTicketCommand body) {
        return ticketService.update(actor, ticketKey, body);
    }

    @PostMapping("/tickets/{ticketKey}/move")
    TicketDetail moveTicket(@AuthenticationPrincipal Actor actor, @PathVariable String ticketKey,
            @Valid @RequestBody MoveTicketCommand body) {
        return ticketService.move(actor, ticketKey, body);
    }

    @DeleteMapping("/tickets/{ticketKey}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteTicket(@AuthenticationPrincipal Actor actor, @PathVariable String ticketKey) {
        ticketService.delete(actor, ticketKey);
    }

    @GetMapping("/tickets/next")
    @ApiResponse(responseCode = "200", description = "The next ticket")
    @ApiResponse(responseCode = "204", description = "No ticket found", content = @Content)
    ResponseEntity<TicketDetail> nextTicket(@AuthenticationPrincipal Actor actor,
            @RequestParam(required = false) String project,
            @RequestParam(required = false) List<TicketStatus> status) {
        return ticketService.next(actor, project, status)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }
}
