package dev.tsumiki.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.tsumiki.IntegrationTest;
import dev.tsumiki.TestData;
import dev.tsumiki.auth.ApiTokenService;
import dev.tsumiki.common.Actor;
import dev.tsumiki.common.NotFoundException;
import dev.tsumiki.common.UserType;
import dev.tsumiki.common.ValidationException;
import dev.tsumiki.project.ProjectService;
import dev.tsumiki.ticket.CreateTicketCommand;
import dev.tsumiki.ticket.TicketService;
import dev.tsumiki.ticket.TicketType;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class GithubAuthorTest {

    @Autowired
    UserService userService;

    @Autowired
    ApiTokenService tokenService;

    @Autowired
    ProjectService projectService;

    @Autowired
    TicketService ticketService;

    @Autowired
    TestData data;

    @Test
    void createsOneInactiveAuthorThatCannotBeManagedTokenizedOrMadeMember() {
        Actor admin = new Actor(data.human("boss"), "boss", UserType.HUMAN, true);
        data.project("APP");

        UserRef author = userService.githubAuthor();

        assertThat(userService.githubAuthor()).isEqualTo(author);
        assertThat(author.name()).isEqualTo("GitHub");
        assertThat(author.type()).isEqualTo(UserType.AGENT);
        assertThat(data.count("app_user", "id = ? and not active and not admin and password_hash is null", author.id()))
                .isOne();
        assertThat(userService.findRefs(List.of(author.id()))).containsEntry(author.id(), author);
        assertThat(userService.list(true)).extracting(UserView::id).doesNotContain(author.id());
        assertThat(userService.findByLogin(author.login())).isEmpty();
        assertThatThrownBy(() -> userService.update(admin, author.id(), new UpdateUserCommand(null, true, null, null)))
                .isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> tokenService.create(admin, author.id(), "sync"))
                .isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> projectService.addMember(admin, "APP", author.id()))
                .isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> ticketService.create(admin, "APP",
                new CreateTicketCommand(TicketType.TASK, "Task", null, null, null, author.id(), null, null)))
                .isInstanceOf(ValidationException.class);
    }
}
