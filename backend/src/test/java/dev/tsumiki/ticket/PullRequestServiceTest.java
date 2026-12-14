package dev.tsumiki.ticket;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import dev.tsumiki.IntegrationTest;
import dev.tsumiki.TestData;
import dev.tsumiki.common.Actor;
import dev.tsumiki.common.UserType;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.time.Instant;
import java.util.List;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class PullRequestServiceTest {

    private static final long REPOSITORY_ID = 4711;
    private static final Instant T1 = Instant.parse("2026-12-01T10:00:00Z");
    private static final Instant T2 = Instant.parse("2026-12-01T11:00:00Z");

    @Autowired
    PullRequestService pullRequestService;

    @Autowired
    TicketService ticketService;

    @Autowired
    CommentService commentService;

    @Autowired
    TestData data;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    EntityManagerFactory entityManagerFactory;

    @Autowired
    EntityManager entityManager;

    long projectId;
    long aliceId;
    Actor alice;

    @BeforeEach
    void createProjectWithMember() {
        projectId = data.project("APP");
        aliceId = data.human("alice");
        data.member(projectId, aliceId);
        alice = new Actor(aliceId, "alice", UserType.HUMAN, false);
    }

    @Test
    void linksReferencedTicketsOfTheProjectOnceWithOneCommentByTheGithubAuthor() {
        task();
        task();
        data.project("OPS");

        PullRequestUpsert first = pullRequestService.upsert(projectId,
                snapshot(12, "app-1 Fix login, see OPS-1 and APP-99", "feature/APP-2-login", T1));
        PullRequestUpsert repeated = pullRequestService.upsert(projectId,
                snapshot(12, "app-1 Fix login, see OPS-1 and APP-99", "feature/APP-2-login", T1));

        assertThat(first).isEqualTo(new PullRequestUpsert(false, null, List.of("APP-1", "APP-2")));
        assertThat(repeated).isEqualTo(new PullRequestUpsert(false, PullRequestState.OPEN, List.of("APP-1", "APP-2")));
        assertThat(data.count("pull_request", "project_id = ?", projectId)).isOne();
        assertThat(commentService.list(alice, "APP-1")).singleElement().satisfies(comment -> {
            assertThat(comment.kind()).isEqualTo(CommentKind.SYSTEM);
            assertThat(comment.body()).isEqualTo("Pull request linked: acme/app#12");
            assertThat(comment.author().name()).isEqualTo("GitHub");
            assertThat(comment.author().type()).isEqualTo(UserType.AGENT);
        });
        assertThat(commentService.list(alice, "APP-2")).hasSize(1);
        assertThat(ticketService.get(alice, "APP-1").pullRequests()).singleElement().isEqualTo(new PullRequestView(
                "acme/app", 12, "https://github.com/acme/app/pull/12", "app-1 Fix login, see OPS-1 and APP-99",
                PullRequestState.OPEN, false, "feature/APP-2-login", CheckState.NONE, false, T1));
    }

    @Test
    void ignoresStaleSnapshotsAndKeepsOldLinksWhenKeysChange() {
        task();
        task();
        pullRequestService.upsert(projectId, snapshot(12, "APP-1 Fix login", "fix", T2));

        PullRequestUpsert stale = pullRequestService.upsert(projectId, snapshot(12, "APP-2 Older", "fix", T1));
        PullRequestUpsert changed = pullRequestService.upsert(projectId, snapshot(12, "APP-2 Fix login", "fix", T2));
        PullRequestUpsert unreferenced = pullRequestService.upsert(projectId, snapshot(12, "Fix login", "fix", T2));

        assertThat(stale).isEqualTo(new PullRequestUpsert(true, PullRequestState.OPEN, List.of()));
        assertThat(changed.ticketKeys()).containsExactly("APP-2");
        assertThat(unreferenced.ticketKeys()).isEmpty();
        assertThat(ticketService.get(alice, "APP-1").pullRequests()).singleElement()
                .extracting(PullRequestView::title).isEqualTo("Fix login");
        assertThat(ticketService.get(alice, "APP-2").pullRequests()).hasSize(1);
        assertThat(ticketService.get(alice, "APP-1").commentCount()).isOne();
    }

    @Test
    void keepsSnapshotsOfTheSameRepositorySeparatePerProject() {
        task();
        long otherProject = data.project("OPS");
        long bobId = data.human("bob");
        data.member(otherProject, bobId);
        data.ticket(otherProject, TicketType.TASK, bobId);
        Actor bob = new Actor(bobId, "bob", UserType.HUMAN, false);

        pullRequestService.upsert(projectId, snapshot(12, "APP-1 OPS-1 Shared", "fix", T1));
        pullRequestService.upsert(otherProject, snapshot(12, "OPS-1 APP-1 Renamed", "fix", T2));

        assertThat(data.count("pull_request", "repository_id = ?", REPOSITORY_ID)).isEqualTo(2);
        assertThat(ticketService.get(alice, "APP-1").pullRequests()).singleElement()
                .extracting(PullRequestView::title).isEqualTo("APP-1 OPS-1 Shared");
        assertThat(ticketService.get(bob, "OPS-1").pullRequests()).singleElement()
                .extracting(PullRequestView::title).isEqualTo("OPS-1 APP-1 Renamed");
    }

    @Test
    void storesHeadShaAndResetsChecksOnlyForANewHead() {
        task();
        pullRequestService.upsert(projectId, snapshot(12, "APP-1", "fix", T1));
        flushAndClear();
        jdbc.sql("update pull_request set checks = 'SUCCESS'").update();

        pullRequestService.upsert(projectId, snapshot(12, "APP-1 Same head", "fix", T2));
        assertThat(ticketService.get(alice, "APP-1").pullRequests().getFirst().checks()).isEqualTo(CheckState.SUCCESS);

        pullRequestService.upsert(projectId, withHead(snapshot(12, "APP-1 New head", "fix", T2), "def456"));
        assertThat(ticketService.get(alice, "APP-1").pullRequests().getFirst().checks()).isEqualTo(CheckState.NONE);
        assertThat(data.count("pull_request", "head_sha = 'def456'")).isOne();
    }

    @Test
    void disconnectAndReconnectKeepSnapshotsAndLinks() {
        task();
        pullRequestService.upsert(projectId, snapshot(12, "APP-1", "fix", T1));

        pullRequestService.setDisconnected(projectId, REPOSITORY_ID, true);
        assertThat(ticketService.get(alice, "APP-1").pullRequests()).singleElement()
                .extracting(PullRequestView::disconnected).isEqualTo(true);

        pullRequestService.setDisconnected(projectId, REPOSITORY_ID, false);
        assertThat(ticketService.get(alice, "APP-1").pullRequests()).singleElement()
                .extracting(PullRequestView::disconnected).isEqualTo(false);
    }

    @Test
    void deletingTicketsRemovesLinksAndDeletingProjectsRemovesSnapshots() {
        task();
        pullRequestService.upsert(projectId, snapshot(12, "APP-1", "fix", T1));

        ticketService.delete(alice, "APP-1");
        flushAndClear();
        assertThat(data.count("ticket_pull_request", "true")).isZero();
        assertThat(data.count("pull_request", "project_id = ?", projectId)).isOne();

        jdbc.sql("delete from project where id = ?").param(projectId).update();
        assertThat(data.count("pull_request", "project_id = ?", projectId)).isZero();
    }

    @Test
    void ordersPullRequestsOpenFirstAndSummarizesByPrecedence() {
        task();
        task();
        task();
        pullRequestService.upsert(projectId, withState(snapshot(3, "APP-1", "a", T1), PullRequestState.MERGED));
        pullRequestService.upsert(projectId, withState(snapshot(5, "APP-1 APP-2", "b", T1), PullRequestState.CLOSED));
        pullRequestService.upsert(projectId, withDraft(snapshot(2, "APP-1", "c", T1)));
        pullRequestService.upsert(projectId, other(snapshot(2, "APP-1", "d", T1)));
        pullRequestService.upsert(projectId, withState(withDraft(snapshot(6, "APP-2", "e", T1)), PullRequestState.MERGED));

        List<PullRequestView> views = ticketService.get(alice, "APP-1").pullRequests();
        assertThat(views).extracting(PullRequestView::repository, PullRequestView::number, PullRequestView::draft)
                .containsExactly(
                        tuple("acme/app", 2L, true),
                        tuple("acme/zoo", 2L, false),
                        tuple("acme/app", 5L, false),
                        tuple("acme/app", 3L, false));
        assertThat(ticketService.get(alice, "APP-2").pullRequests()).extracting(PullRequestView::draft)
                .containsOnly(false);
        assertThat(ticketService.list(alice, "APP", filter()).items())
                .extracting(TicketSummary::pullRequestState)
                .containsExactly(PullRequestState.OPEN, PullRequestState.MERGED, null);
        assertThat(ticketService.get(alice, "APP-3").pullRequests()).isEmpty();
    }

    @Test
    void loadsPullRequestsOfAListWithAFixedNumberOfQueries() {
        task();
        pullRequestService.upsert(projectId, snapshot(1, "APP-1", "fix", T1));
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        try {
            statistics.clear();
            ticketService.list(alice, "APP", filter());
            long oneTicket = statistics.getPrepareStatementCount();
            for (int i = 2; i <= 4; i++) {
                task();
                pullRequestService.upsert(projectId, snapshot(i, "APP-" + i + " APP-1", "fix", T1));
            }

            statistics.clear();
            assertThat(ticketService.list(alice, "APP", filter()).items()).hasSize(4);
            assertThat(statistics.getPrepareStatementCount()).isEqualTo(oneTicket);
        } finally {
            statistics.setStatisticsEnabled(false);
        }
    }

    /** Writes pending changes and forgets loaded entities, around plain SQL. */
    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }

    private void task() {
        data.ticket(projectId, TicketType.TASK, aliceId);
    }

    private static TicketFilter filter() {
        return new TicketFilter(null, null, null, null, null, null, null, null, null);
    }

    private static PullRequestSnapshot snapshot(long number, String title, String headRef, Instant updatedAt) {
        return new PullRequestSnapshot(REPOSITORY_ID, "acme/app", number, title, PullRequestState.OPEN, false,
                headRef, "main", "abc123", updatedAt, null);
    }

    private static PullRequestSnapshot withHead(PullRequestSnapshot s, String headSha) {
        return new PullRequestSnapshot(s.repositoryId(), s.repository(), s.number(), s.title(), s.state(), s.draft(),
                s.headRef(), s.baseRef(), headSha, s.updatedAt(), s.mergedAt());
    }

    private static PullRequestSnapshot withState(PullRequestSnapshot s, PullRequestState state) {
        return new PullRequestSnapshot(s.repositoryId(), s.repository(), s.number(), s.title(), state, s.draft(),
                s.headRef(), s.baseRef(), s.headSha(), s.updatedAt(),
                state == PullRequestState.MERGED ? s.updatedAt() : null);
    }

    private static PullRequestSnapshot withDraft(PullRequestSnapshot s) {
        return new PullRequestSnapshot(s.repositoryId(), s.repository(), s.number(), s.title(), s.state(), true,
                s.headRef(), s.baseRef(), s.headSha(), s.updatedAt(), s.mergedAt());
    }

    private static PullRequestSnapshot other(PullRequestSnapshot s) {
        return new PullRequestSnapshot(REPOSITORY_ID + 1, "acme/zoo", s.number(), s.title(), s.state(), s.draft(),
                s.headRef(), s.baseRef(), s.headSha(), s.updatedAt(), s.mergedAt());
    }
}
