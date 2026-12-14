package dev.tsumiki;

import dev.tsumiki.sprint.SprintState;
import dev.tsumiki.ticket.TicketType;
import javax.sql.DataSource;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Inserts rows with sensible defaults via SQL and returns their ids. Entities are
 * package-private, so tests use this to create rows owned by other features.
 * Runs in the caller's transaction.
 */
@TestComponent
public class TestData {

    private final JdbcClient jdbc;

    public TestData(DataSource dataSource) {
        this.jdbc = JdbcClient.create(dataSource);
    }

    public long human(String login) {
        return jdbc.sql("insert into app_user (login, name, type, password_hash) values (?, ?, 'HUMAN', 'hash') returning id")
                .params(login, login)
                .query(Long.class)
                .single();
    }

    public long agent(String login) {
        return jdbc.sql("insert into app_user (login, name, type) values (?, ?, 'AGENT') returning id")
                .params(login, login)
                .query(Long.class)
                .single();
    }

    public long project(String key) {
        return jdbc.sql("insert into project (key, name) values (?, ?) returning id")
                .params(key, key + " project")
                .query(Long.class)
                .single();
    }

    public void member(long projectId, long userId) {
        jdbc.sql("insert into project_member (project_id, user_id) values (?, ?)")
                .params(projectId, userId)
                .update();
    }

    public long sprint(long projectId, SprintState state) {
        return jdbc.sql("insert into sprint (project_id, name, state) values (?, 'Sprint', ?) returning id")
                .params(projectId, state.name())
                .query(Long.class)
                .single();
    }

    /** A ticket in the backlog, numbered from the project's ticket counter. */
    public long ticket(long projectId, TicketType type, long reporterId) {
        return ticket(projectId, type, reporterId, null, null);
    }

    public long ticket(long projectId, TicketType type, long reporterId, Long epicId, Long sprintId) {
        int number = jdbc.sql("update project set ticket_counter = ticket_counter + 1 where id = ? returning ticket_counter")
                .param(projectId)
                .query(Integer.class)
                .single();
        return jdbc.sql("""
                        insert into ticket (project_id, number, type, title, reporter_id, epic_id, sprint_id, sort_order)
                        values (?, ?, ?, ?, ?, ?, ?, ?) returning id""")
                .params(projectId, number, type.name(), "Ticket " + number, reporterId, epicId, sprintId, number * 1000.0)
                .query(Long.class)
                .single();
    }

    public long comment(long ticketId, long authorId) {
        return jdbc.sql("insert into comment (ticket_id, author_id, body) values (?, ?, 'A comment') returning id")
                .params(ticketId, authorId)
                .query(Long.class)
                .single();
    }

    /** A connected GitHub repository with a dummy encrypted token, due now. */
    public long githubConnection(long projectId, long repositoryId, String repository) {
        return jdbc.sql("""
                        insert into github_connection (project_id, repository_id, repository, token_ciphertext, nonce, next_attempt_at)
                        values (?, ?, ?, ?, ?, now()) returning id""")
                .params(projectId, repositoryId, repository, new byte[32], new byte[12])
                .query(Long.class)
                .single();
    }

    /** Number of rows in {@code table} matching {@code where}, e.g. {@code count("ticket", "project_id = ?", id)}. */
    public long count(String table, String where, Object... args) {
        return jdbc.sql("select count(*) from " + table + " where " + where)
                .params(args)
                .query(Long.class)
                .single();
    }

    /** Removes a project and everything it owns, plus the given users. For tests that commit. */
    public void deleteProjectAndUsers(long projectId, long... userIds) {
        jdbc.sql("delete from project where id = ?").param(projectId).update();
        deleteUsers(userIds);
    }

    /** Removes users without tickets or comments, with their tokens. For tests that commit. */
    public void deleteUsers(long... userIds) {
        for (long userId : userIds) {
            jdbc.sql("delete from app_user where id = ?").param(userId).update();
        }
    }
}
