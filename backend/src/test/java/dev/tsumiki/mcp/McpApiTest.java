package dev.tsumiki.mcp;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tsumiki.TestData;
import dev.tsumiki.TestcontainersConfiguration;
import dev.tsumiki.auth.ApiTokenService;
import dev.tsumiki.common.Actor;
import dev.tsumiki.common.UserType;
import dev.tsumiki.project.ProjectService;
import dev.tsumiki.project.UpdateProjectCommand;
import dev.tsumiki.sprint.SprintState;
import dev.tsumiki.ticket.PullRequestService;
import dev.tsumiki.ticket.PullRequestSnapshot;
import dev.tsumiki.ticket.PullRequestState;
import dev.tsumiki.ticket.TicketType;
import dev.tsumiki.user.CreateUserCommand;
import dev.tsumiki.user.UpdateUserCommand;
import dev.tsumiki.user.UserService;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The MCP endpoint over real HTTP (the SDK servlet is outside MockMvc), with the SDK's client and
 * an agent's bearer token. Data is committed, so each test removes it again.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({TestcontainersConfiguration.class, TestData.class})
class McpApiTest {

    private static final Actor SYSTEM = new Actor(0, "system", UserType.HUMAN, true);
    private static final String PASSWORD = "secret-password";

    @LocalServerPort
    int port;

    @Autowired
    TestData data;

    @Autowired
    ProjectService projectService;

    @Autowired
    UserService userService;

    @Autowired
    ApiTokenService tokenService;

    @Autowired
    PullRequestService pullRequestService;

    @Autowired
    JsonMapper json;

    long projectId;
    long botId;
    long aliceId;
    long outsiderId;
    String botToken;
    /** Set by tests that link pull requests, which create the GitHub author. */
    long githubAuthorId;

    @BeforeEach
    void createProjectWithAgent() {
        projectId = data.project("MCP");
        botId = agent("mcp-bot");
        aliceId = userService.create(SYSTEM, new CreateUserCommand("mcp-alice", "mcp-alice", UserType.HUMAN,
                PASSWORD, false)).id();
        outsiderId = agent("mcp-outsider");
        data.member(projectId, botId);
        data.member(projectId, aliceId);
        botToken = tokenService.create(SYSTEM, botId, "test").token();
    }

    @AfterEach
    void cleanUp() {
        data.deleteProjectAndUsers(projectId, botId, aliceId, outsiderId, githubAuthorId);
    }

    @Test
    void createsAndChangesTicketsByKeyAndLogin() {
        long sprintId = data.sprint(projectId, SprintState.PLANNED);
        projectService.update(SYSTEM, "MCP", new UpdateProjectCommand(null, "Reviewer: mcp-alice"));
        try (McpSyncClient client = client(botToken)) {
            assertThat(error(call(client, "create_ticket", Map.of("project", "MCP", "type", "TASK", "title", " "))))
                    .startsWith("title "); // the validator message follows the server locale
            call(client, "create_ticket", Map.of("project", "MCP", "type", "EPIC", "title", "Login",
                    "description", "Let users *in*"));
            JsonNode created = result(call(client, "create_ticket", Map.of("project", "MCP", "type", "TASK",
                    "title", "Add login form", "description", "Use **MUI**", "priority", "HIGH", "epic", "MCP-1",
                    "assignee", "me", "status", "DRAFT")));
            assertThat(created.path("key").asString()).isEqualTo("MCP-2");
            assertThat(created.path("status").asString()).isEqualTo("DRAFT");
            assertThat(created.path("assignee").path("login").asString()).isEqualTo("mcp-bot");
            assertThat(created.path("epic").path("key").asString()).isEqualTo("MCP-1");
            pullRequestService.upsert(projectId, new PullRequestSnapshot(1, "acme/app", 12, "MCP-2 Login form",
                    PullRequestState.OPEN, true, "mcp-2-login", "main", "abc123", Instant.EPOCH, null));
            githubAuthorId = userService.githubAuthor().id();
            JsonNode inEpic = result(call(client, "get_ticket", Map.of("key", "MCP-2")));
            assertThat(inEpic.path("epic").path("description").asString()).isEqualTo("Let users *in*");
            assertThat(inEpic.path("epic").path("pullRequests").isArray()).isTrue();
            assertThat(inEpic.path("epic").path("pullRequests").isEmpty()).isTrue();
            assertThat(inEpic.path("epic").path("pullRequestState").isNull()).isTrue();
            assertThat(inEpic.path("ticket").path("pullRequestState").asString()).isEqualTo("OPEN");
            JsonNode pullRequest = inEpic.path("ticket").path("pullRequests").path(0);
            assertThat(pullRequest.path("url").asString()).isEqualTo("https://github.com/acme/app/pull/12");
            assertThat(pullRequest.path("draft").asBoolean()).isTrue();
            assertThat(pullRequest.path("checks").asString()).isEqualTo("NONE");
            assertThat(inEpic.path("project").path("description").asString()).isEqualTo("Reviewer: mcp-alice");

            result(call(client, "update_ticket", Map.of("key", "MCP-2", "title", "Add login page", "epic", "none")));
            result(call(client, "set_status", Map.of("key", "MCP-2", "status", "IN_PROGRESS")));
            result(call(client, "assign_ticket", Map.of("key", "MCP-2", "assignee", "mcp-alice")));
            result(call(client, "move_to_sprint", Map.of("key", "MCP-2", "sprint", String.valueOf(sprintId))));
            JsonNode comment = result(call(client, "add_comment", Map.of("key", "MCP-2", "body", "Found the cause")));
            assertThat(comment.path("author").path("login").asString()).isEqualTo("mcp-bot");
            JsonNode edited = result(call(client, "edit_comment",
                    Map.of("id", comment.path("id").asLong(), "body", "Found the **root** cause")));
            assertThat(edited.path("body").asString()).isEqualTo("Found the **root** cause");
            assertThat(error(call(client, "update_ticket", Map.of("key", "MCP-2", "title", "Stale", "version", 0))))
                    .startsWith("Ticket MCP-2 was changed in the meantime");
            assertThat(error(call(client, "update_ticket", Map.of("key", "MCP-2", "description", "Blind"))))
                    .startsWith("version is required when changing the description");

            JsonNode read = result(call(client, "get_ticket", Map.of("key", "MCP-2")));
            JsonNode ticket = read.path("ticket");
            assertThat(ticket.path("title").asString()).isEqualTo("Add login page");
            assertThat(ticket.path("description").asString()).isEqualTo("Use **MUI**");
            assertThat(ticket.path("priority").asString()).isEqualTo("HIGH");
            assertThat(ticket.path("epic").isNull()).isTrue();
            assertThat(read.path("epic").isNull()).isTrue();
            assertThat(ticket.path("status").asString()).isEqualTo("IN_PROGRESS");
            assertThat(ticket.path("assignee").path("login").asString()).isEqualTo("mcp-alice");
            assertThat(ticket.path("sprintId").asLong()).isEqualTo(sprintId);
            JsonNode comments = read.path("comments");
            assertThat(comments.valueStream().map(c -> c.path("body").asString()))
                    .containsExactly("Pull request linked: acme/app#12", "Epic: MCP-1 → none",
                            "Status: DRAFT → IN_PROGRESS", "Assignee: mcp-bot → mcp-alice", "Moved to sprint \"Sprint\"", "Found the **root** cause");
            assertThat(error(call(client, "edit_comment",
                    Map.of("id", comments.path(0).path("id").asLong(), "body", "Changed"))))
                    .isEqualTo("System comments cannot be changed");

            result(call(client, "move_to_sprint", Map.of("key", "MCP-2", "sprint", "backlog")));
            assertThat(result(call(client, "get_ticket", Map.of("key", "MCP-2"))).path("ticket").path("sprintId").isNull())
                    .isTrue();
        }
    }

    @Test
    void listsProjectsSprintsAndTicketsAndFindsTheNextTicket() {
        long sprintId = data.sprint(projectId, SprintState.ACTIVE);
        try (McpSyncClient client = client(botToken)) {
            assertThat(error(call(client, "next_ticket", Map.of()))).isNull();
            assertThat(text(call(client, "next_ticket", Map.of()))).startsWith("No ticket is assigned to you");
            call(client, "create_ticket", Map.of("project", "MCP", "type", "BUG", "title", "Crash", "assignee", "mcp-alice"));
            call(client, "create_ticket", Map.of("project", "MCP", "type", "TASK", "title", "Fix", "assignee", "me"));
            call(client, "set_status", Map.of("key", "MCP-2", "status", "ANALYSIS"));
            call(client, "add_comment", Map.of("key", "MCP-2", "body", "Looking into it"));

            assertThat(result(call(client, "list_projects", Map.of())).valueStream().map(p -> p.path("key").asString()))
                    .containsExactly("MCP");
            assertThat(result(call(client, "list_sprints", Map.of("project", "MCP", "state", "ACTIVE")))
                    .valueStream().map(s -> s.path("id").asLong())).containsExactly(sprintId);
            assertThat(result(call(client, "list_tickets", Map.of("project", "MCP", "assignee", "mcp-alice")))
                    .valueStream().map(t -> t.path("key").asString())).containsExactly("MCP-1");
            assertThat(result(call(client, "list_tickets", Map.of("project", "MCP", "status", List.of("ANALYSIS"),
                    "type", "TASK", "limit", 1))).valueStream().map(t -> t.path("key").asString())).containsExactly("MCP-2");
            assertThat(error(call(client, "list_tickets", Map.of("project", "MCP", "assignee", "ghost"))))
                    .isEqualTo("User ghost not found");

            JsonNode sprint = result(call(client, "create_sprint", Map.of("project", "MCP", "name", "Next",
                    "goal", "Ship *it*", "startDate", "2026-12-14", "endDate", "2026-12-28")));
            assertThat(sprint.path("state").asString()).isEqualTo("PLANNED");
            assertThat(sprint.path("goal").asString()).isEqualTo("Ship *it*");
            assertThat(sprint.path("endDate").asString()).isEqualTo("2026-12-28");
            assertThat(result(call(client, "list_sprints", Map.of("project", "MCP", "state", "PLANNED")))
                    .valueStream().map(s -> s.path("id").asLong())).containsExactly(sprint.path("id").asLong());
            assertThat(error(call(client, "create_sprint", Map.of("project", "MCP", "name", "X", "startDate", "14.12."))))
                    .isEqualTo("startDate must be a date like 2026-12-14");
            assertThat(error(call(client, "create_sprint", Map.of("project", "MCP", "name", "X",
                    "startDate", "2026-12-14", "endDate", "2026-12-13"))))
                    .isEqualTo("endDate must not be before the start date");

            JsonNode next = result(call(client, "next_ticket", Map.of("project", "MCP")));
            assertThat(next.path("ticket").path("key").asString()).isEqualTo("MCP-2");
            assertThat(next.path("comments").valueStream().map(c -> c.path("body").asString()))
                    .contains("Looking into it");
        }
    }

    @Test
    void sendsTheAgentWorkflowAsServerInstructions() {
        try (McpSyncClient client = client(botToken)) {
            assertThat(client.getServerInstructions()).contains("next_ticket", "REVIEW");
        }
    }

    @Test
    void nonMemberGetsNotFoundErrors() {
        data.ticket(projectId, TicketType.TASK, aliceId);
        try (McpSyncClient client = client(tokenService.create(SYSTEM, outsiderId, "test").token())) {
            assertThat(result(call(client, "list_projects", Map.of())).isEmpty()).isTrue();
            assertThat(error(call(client, "get_ticket", Map.of("key", "MCP-1")))).isEqualTo("Project MCP not found");
            assertThat(error(call(client, "list_tickets", Map.of("project", "MCP")))).isEqualTo("Project MCP not found");
        }
    }

    @Test
    void acceptsOnlyValidBearerTokens() throws Exception {
        try (HttpClient browser = HttpClient.newBuilder().cookieHandler(new CookieManager()).build()) {
            assertThat(post(browser, null)).isEqualTo(401);
            login(browser, "mcp-alice");
            assertThat(post(browser, null)).as("session instead of token").isEqualTo(401);
        }
        userService.update(SYSTEM, botId, new UpdateUserCommand(null, false, null, null));
        try (HttpClient http = HttpClient.newHttpClient()) {
            assertThat(post(http, botToken)).as("inactive agent").isEqualTo(401);
        }
    }

    private long agent(String login) {
        return userService.create(SYSTEM, new CreateUserCommand(login, login, UserType.AGENT, null, false)).id();
    }

    private McpSyncClient client(String token) {
        HttpClientStreamableHttpTransport transport = HttpClientStreamableHttpTransport.builder("http://localhost:" + port)
                .endpoint("/mcp")
                .requestBuilder(HttpRequest.newBuilder().header("Authorization", "Bearer " + token))
                .build();
        McpSyncClient client = McpClient.sync(transport).build();
        client.initialize();
        return client;
    }

    /** An initialize request as plain HTTP; returns the status code. */
    private int post(HttpClient http, String token) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(uri("/mcp"))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json, text/event-stream")
                .POST(HttpRequest.BodyPublishers.ofString("""
                        {"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2025-06-18",
                        "capabilities":{},"clientInfo":{"name":"test","version":"1"}}}"""));
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return http.send(request.build(), HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    /** Logs in like the browser does: fetch the XSRF cookie, then post the credentials with it. */
    private void login(HttpClient browser, String login) throws Exception {
        browser.send(HttpRequest.newBuilder(uri("/api/auth/me")).build(), HttpResponse.BodyHandlers.discarding());
        String xsrf = ((CookieManager) browser.cookieHandler().orElseThrow()).getCookieStore().getCookies().stream()
                .filter(cookie -> cookie.getName().equals("XSRF-TOKEN"))
                .findFirst().orElseThrow().getValue();
        HttpResponse<Void> response = browser.send(HttpRequest.newBuilder(uri("/api/auth/login"))
                .header("Content-Type", "application/json")
                .header("X-XSRF-TOKEN", xsrf)
                .POST(HttpRequest.BodyPublishers.ofString(
                        "{\"login\":\"%s\",\"password\":\"%s\"}".formatted(login, PASSWORD)))
                .build(), HttpResponse.BodyHandlers.discarding());
        assertThat(response.statusCode()).isEqualTo(200);
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    private static CallToolResult call(McpSyncClient client, String tool, Map<String, Object> arguments) {
        return client.callTool(new CallToolRequest(tool, arguments));
    }

    private static String text(CallToolResult result) {
        return ((TextContent) result.content().getFirst()).text();
    }

    /** The JSON result of a successful call. */
    private JsonNode result(CallToolResult result) {
        assertThat(result.isError()).as(text(result)).isNotEqualTo(Boolean.TRUE);
        return json.readTree(text(result));
    }

    /** The message of a failed call, null if it succeeded. */
    private static String error(CallToolResult result) {
        return Boolean.TRUE.equals(result.isError()) ? text(result) : null;
    }
}
