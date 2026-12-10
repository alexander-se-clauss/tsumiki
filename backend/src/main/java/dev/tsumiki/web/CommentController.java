package dev.tsumiki.web;

import dev.tsumiki.common.Actor;
import dev.tsumiki.common.PageView;
import dev.tsumiki.ticket.ActivityItem;
import dev.tsumiki.ticket.CommentCommand;
import dev.tsumiki.ticket.CommentService;
import dev.tsumiki.ticket.CommentView;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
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
class CommentController {

    private final CommentService commentService;

    @GetMapping("/projects/{key}/activity")
    PageView<ActivityItem> listActivity(@AuthenticationPrincipal Actor actor, @PathVariable String key,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "50") int size) {
        return commentService.activity(actor, key, page, size);
    }

    @GetMapping("/tickets/{ticketKey}/comments")
    List<CommentView> listComments(@AuthenticationPrincipal Actor actor, @PathVariable String ticketKey) {
        return commentService.list(actor, ticketKey);
    }

    @PostMapping("/tickets/{ticketKey}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    CommentView addComment(@AuthenticationPrincipal Actor actor, @PathVariable String ticketKey,
            @Valid @RequestBody CommentCommand body) {
        return commentService.add(actor, ticketKey, body);
    }

    @PatchMapping("/comments/{id}")
    CommentView updateComment(@AuthenticationPrincipal Actor actor, @PathVariable long id,
            @Valid @RequestBody CommentCommand body) {
        return commentService.update(actor, id, body);
    }

    @DeleteMapping("/comments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteComment(@AuthenticationPrincipal Actor actor, @PathVariable long id) {
        commentService.delete(actor, id);
    }
}
