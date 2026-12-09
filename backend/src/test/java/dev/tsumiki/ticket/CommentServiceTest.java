package dev.tsumiki.ticket;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import dev.tsumiki.IntegrationTest;
import dev.tsumiki.TestData;
import dev.tsumiki.common.Actor;
import dev.tsumiki.common.ForbiddenException;
import dev.tsumiki.common.NotFoundException;
import dev.tsumiki.common.UserType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class CommentServiceTest {

    @Autowired
    CommentService commentService;

    @Autowired
    TicketService ticketService;

    @Autowired
    TestData data;

    Actor alice;
    Actor claude;

    @BeforeEach
    void createTicket() {
        long projectId = data.project("APP");
        alice = new Actor(data.human("alice"), "alice", UserType.HUMAN, false);
        claude = new Actor(data.agent("claude"), "claude", UserType.AGENT, false);
        data.member(projectId, alice.userId());
        data.member(projectId, claude.userId());
        data.ticket(projectId, TicketType.TASK, alice.userId());
    }

    @Test
    void listsCommentsOldestFirst() {
        commentService.add(alice, "APP-1", body("First"));
        commentService.add(claude, "APP-1", body("Second"));

        assertThat(commentService.list(claude, "APP-1"))
                .extracting(CommentView::body, c -> c.author().login(), CommentView::kind, CommentView::ticketKey)
                .containsExactly(
                        tuple("First", "alice", CommentKind.USER, "APP-1"),
                        tuple("Second", "claude", CommentKind.USER, "APP-1"));
    }

    @Test
    void onlyTheAuthorEditsAndDeletesTheirComment() {
        CommentView comment = commentService.add(alice, "APP-1", body("Draft"));

        assertThatThrownBy(() -> commentService.update(claude, comment.id(), body("Hijacked")))
                .isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> commentService.delete(claude, comment.id())).isInstanceOf(ForbiddenException.class);
        CommentView edited = commentService.update(alice, comment.id(), body("Final"));
        commentService.delete(alice, comment.id());

        assertThat(edited.body()).isEqualTo("Final");
        assertThat(commentService.list(alice, "APP-1")).isEmpty();
    }

    @Test
    void adminDeletesAnyUserCommentButNotSystemComments() {
        Actor admin = new Actor(data.human("root"), "root", UserType.HUMAN, true);
        CommentView comment = commentService.add(claude, "APP-1", body("Noise"));
        ticketService.update(alice, "APP-1", new UpdateTicketCommand(null, null, TicketStatus.DONE, null,
                null, null, null, null));
        CommentView system = commentService.list(alice, "APP-1").getLast();

        commentService.delete(admin, comment.id());

        assertThat(system.kind()).isEqualTo(CommentKind.SYSTEM);
        assertThatThrownBy(() -> commentService.delete(admin, system.id())).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> commentService.delete(alice, system.id())).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> commentService.update(alice, system.id(), body("Rewritten")))
                .isInstanceOf(ForbiddenException.class);
        assertThat(commentService.list(alice, "APP-1")).containsExactly(system);
    }

    @Test
    void nonMemberCannotSeeComments() {
        CommentView comment = commentService.add(alice, "APP-1", body("Internal"));
        Actor bob = new Actor(data.human("bob"), "bob", UserType.HUMAN, false);

        assertThatThrownBy(() -> commentService.list(bob, "APP-1")).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> commentService.add(bob, "APP-1", body("Hi"))).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> commentService.update(bob, comment.id(), body("Hi")))
                .isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> commentService.delete(bob, comment.id())).isInstanceOf(NotFoundException.class);
    }

    private static CommentCommand body(String body) {
        return new CommentCommand(body);
    }
}
