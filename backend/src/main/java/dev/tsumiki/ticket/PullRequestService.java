package dev.tsumiki.ticket;

import dev.tsumiki.project.ProjectRef;
import dev.tsumiki.project.ProjectService;
import dev.tsumiki.user.UserService;
import java.time.Clock;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Local snapshots of GitHub pull requests and their links to tickets, for the GitHub sync. Snapshots
 * are scoped by project, GitHub repository id and number, so two projects never share one. No
 * method checks an actor: callers are the sync jobs, which check the connection themselves. All
 * methods join the caller's transaction, so the sync can store a snapshot and act on the result
 * atomically.
 */
@Service
@RequiredArgsConstructor
public class PullRequestService {

    /** Ticket keys in pull request titles and branch names (docs/spec/api.md), in any case. */
    private static final Pattern KEY = Pattern.compile("\\b([A-Za-z][A-Za-z0-9]{1,9})-([1-9][0-9]{0,8})\\b");
    private static final Comparator<PullRequestView> VIEW_ORDER =
            Comparator.comparing((PullRequestView view) -> view.state() != PullRequestState.OPEN)
                    .thenComparing(PullRequestView::number, Comparator.reverseOrder())
                    .thenComparing(PullRequestView::repository);

    private final PullRequestRepository pullRequests;
    private final TicketPullRequestRepository links;
    private final TicketRepository tickets;
    private final CommentRepository comments;
    private final ProjectService projectService;
    private final UserService userService;
    private final Clock clock;

    /**
     * Stores the snapshot unless the stored one is newer, and links the tickets of the project its
     * title and head ref reference. A new head commit resets the checks to NONE; a new head or state
     * makes them due. Each new link is logged once as a SYSTEM comment of the GitHub author; existing
     * links are kept.
     */
    @Transactional
    public PullRequestUpsert upsert(long projectId, PullRequestSnapshot snapshot) {
        PullRequestEntity pullRequest = pullRequests.findByProjectIdAndRepositoryIdAndNumber(
                        projectId, snapshot.repositoryId(), snapshot.number())
                .orElse(null);
        if (pullRequest != null && snapshot.updatedAt().isBefore(pullRequest.getUpdatedAt())) {
            return new PullRequestUpsert(true, pullRequest.getState(), List.of());
        }
        PullRequestState previousState = pullRequest == null ? null : pullRequest.getState();
        if (pullRequest == null) {
            pullRequest = new PullRequestEntity(projectId, snapshot.repositoryId(), snapshot.number(), snapshot.headSha());
        } else if (!pullRequest.getHeadSha().equals(snapshot.headSha())) {
            pullRequest.setHeadSha(snapshot.headSha());
            pullRequest.setChecks(CheckState.NONE);
            pullRequest.setChecksDue(true);
        }
        if (snapshot.state() != previousState) {
            pullRequest.setChecksDue(true);
        }
        pullRequest.setRepository(snapshot.repository());
        pullRequest.setTitle(snapshot.title());
        pullRequest.setState(snapshot.state());
        pullRequest.setDraft(snapshot.draft());
        pullRequest.setHeadRef(snapshot.headRef());
        pullRequest.setBaseRef(snapshot.baseRef());
        pullRequest.setUpdatedAt(snapshot.updatedAt());
        pullRequest.setMergedAt(snapshot.mergedAt());
        pullRequests.save(pullRequest);

        ProjectRef project = projectService.ref(projectId);
        List<TicketEntity> referenced = referencedTickets(project, snapshot);
        link(pullRequest, referenced);
        return new PullRequestUpsert(false, previousState,
                referenced.stream().map(ticket -> TicketLookup.key(project, ticket)).sorted().toList());
    }

    /**
     * Marks the pull requests of a repository in the project as disconnected, or connected again.
     * Snapshots and links are kept either way; the checks of all of them become due.
     */
    @Transactional
    public void setDisconnected(long projectId, long repositoryId, boolean disconnected) {
        pullRequests.setDisconnected(projectId, repositoryId, disconnected);
    }

    /**
     * The distinct head commits of the repository whose checks have to be read: those of linked pull
     * requests that are open, or closed with checks not read yet or still pending.
     */
    @Transactional(readOnly = true)
    public List<String> headsToCheck(long projectId, long repositoryId) {
        return pullRequests.findHeadsToCheck(projectId, repositoryId);
    }

    /**
     * Stores the result of a head commit for the pull requests of the repository that still have
     * exactly this head. Pending checks stay due.
     */
    @Transactional
    public void setChecks(long projectId, long repositoryId, String headSha, CheckState checks) {
        pullRequests.setChecks(projectId, repositoryId, headSha, checks, checks == CheckState.PENDING);
    }

    /** The pull requests linked to each of the tickets in view order, loaded in one query. */
    Map<Long, List<PullRequestView>> viewsByTicketId(Collection<Long> ticketIds) {
        if (ticketIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, List<PullRequestView>> views = pullRequests.findLinked(ticketIds).stream()
                .collect(Collectors.groupingBy(PullRequestRepository.LinkedPullRequest::ticketId,
                        Collectors.mapping(linked -> toView(linked.pullRequest()), Collectors.toList())));
        views.replaceAll((ticketId, list) -> list.stream().sorted(VIEW_ORDER).toList());
        return views;
    }

    /** The summary state of a ticket: the first by precedence (open, merged, closed), null without links. */
    static PullRequestState summaryState(List<PullRequestView> views) {
        return views.stream().map(PullRequestView::state).min(Comparator.naturalOrder()).orElse(null);
    }

    /** The tickets of the project referenced by key in the title or head ref; other keys are ignored. */
    private List<TicketEntity> referencedTickets(ProjectRef project, PullRequestSnapshot snapshot) {
        Set<Integer> numbers = new LinkedHashSet<>();
        Matcher matcher = KEY.matcher(snapshot.title() + "\n" + snapshot.headRef());
        while (matcher.find()) {
            if (matcher.group(1).toUpperCase(Locale.ROOT).equals(project.key())) {
                numbers.add(Integer.parseInt(matcher.group(2)));
            }
        }
        return numbers.isEmpty() ? List.of() : tickets.findByProjectIdAndNumberIn(project.id(), numbers);
    }

    private void link(PullRequestEntity pullRequest, List<TicketEntity> referenced) {
        Set<Long> linked = new HashSet<>(pullRequests.findLinkedTicketIds(pullRequest.getId()));
        List<TicketEntity> unlinked = referenced.stream().filter(ticket -> !linked.contains(ticket.getId())).toList();
        if (unlinked.isEmpty()) {
            return;
        }
        long authorId = userService.githubAuthor().id();
        String body = "Pull request linked: " + pullRequest.getRepository() + "#" + pullRequest.getNumber();
        for (TicketEntity ticket : unlinked) {
            links.save(new TicketPullRequestEntity(ticket.getId(), pullRequest.getId()));
            comments.save(new CommentEntity(ticket.getId(), authorId, CommentKind.SYSTEM, body, clock.instant()));
        }
    }

    private static PullRequestView toView(PullRequestEntity pullRequest) {
        return new PullRequestView(pullRequest.getRepository(), pullRequest.getNumber(),
                "https://github.com/" + pullRequest.getRepository() + "/pull/" + pullRequest.getNumber(),
                pullRequest.getTitle(), pullRequest.getState(),
                pullRequest.isDraft() && pullRequest.getState() == PullRequestState.OPEN, pullRequest.getHeadRef(),
                pullRequest.getChecks(), pullRequest.isDisconnected(), pullRequest.getUpdatedAt());
    }
}
