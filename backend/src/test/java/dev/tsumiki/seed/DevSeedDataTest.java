package dev.tsumiki.seed;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tsumiki.IntegrationTest;
import dev.tsumiki.TestData;
import dev.tsumiki.project.ProjectService;
import dev.tsumiki.sprint.SprintService;
import dev.tsumiki.ticket.CommentService;
import dev.tsumiki.ticket.TicketStatus;
import dev.tsumiki.ticket.TicketService;
import dev.tsumiki.user.UserService;
import java.time.Clock;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class DevSeedDataTest {

    @Autowired
    ApplicationContext context;

    @Autowired
    UserService userService;

    @Autowired
    ProjectService projectService;

    @Autowired
    SprintService sprintService;

    @Autowired
    TicketService ticketService;

    @Autowired
    CommentService commentService;

    @Autowired
    Clock clock;

    @Autowired
    TestData data;

    @Test
    void isNotActiveByDefault() {
        assertThat(context.getBeanNamesForType(DevSeedData.class)).isEmpty();
    }

    @Test
    void seedsDemoProjectOnce() {
        userService.bootstrapAdmin("seed-admin", "seed-password");
        DevSeedData seed = new DevSeedData(userService, projectService, sprintService, ticketService, commentService,
                clock, "seed-admin");

        seed.seed();
        seed.seed();

        assertThat(data.count("app_user", "login = ?", DevSeedData.AGENT)).isOne();
        assertThat(data.count("project", "key = ?", DevSeedData.PROJECT)).isOne();
        assertThat(data.count("sprint", "state in ('ACTIVE', 'PLANNED')")).isEqualTo(2);
        assertThat(data.count("ticket", "true")).isEqualTo(10);
        for (TicketStatus status : TicketStatus.values()) {
            assertThat(data.count("ticket", "type <> 'EPIC' and status = ?", status.name())).as(status.name()).isPositive();
        }
    }
}
