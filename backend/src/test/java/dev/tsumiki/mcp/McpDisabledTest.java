package dev.tsumiki.mcp;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tsumiki.TestData;
import dev.tsumiki.TestcontainersConfiguration;
import dev.tsumiki.auth.ApiTokenService;
import dev.tsumiki.common.Actor;
import dev.tsumiki.common.UserType;
import dev.tsumiki.user.CreateUserCommand;
import dev.tsumiki.user.UserService;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;

/** With {@code tsumiki.mcp.enabled=false} there are no MCP beans and no endpoint, the REST API still works. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "tsumiki.mcp.enabled=false")
@Import({TestcontainersConfiguration.class, TestData.class})
class McpDisabledTest {

    private static final Actor SYSTEM = new Actor(0, "system", UserType.HUMAN, true);

    @LocalServerPort
    int port;

    @Autowired
    ApplicationContext context;

    @Autowired
    UserService userService;

    @Autowired
    ApiTokenService tokenService;

    @Autowired
    TestData data;

    @Test
    void removesEndpointAndBeans() throws Exception {
        assertThat(context.getBeanNamesForType(TsumikiTools.class)).isEmpty();
        long agentId = userService.create(SYSTEM, new CreateUserCommand("off-bot", "off-bot", UserType.AGENT, null, false)).id();
        try (HttpClient http = HttpClient.newHttpClient()) {
            String token = tokenService.create(SYSTEM, agentId, "test").token();
            assertThat(send(http, HttpRequest.newBuilder(uri("/mcp")).POST(HttpRequest.BodyPublishers.ofString("{}")), token))
                    .isEqualTo(404);
            assertThat(send(http, HttpRequest.newBuilder(uri("/api/projects")).GET(), token)).isEqualTo(200);
        } finally {
            data.deleteUsers(agentId);
        }
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    private static int send(HttpClient http, HttpRequest.Builder request, String token) throws Exception {
        request.header("Authorization", "Bearer " + token).header("Content-Type", "application/json");
        return http.send(request.build(), HttpResponse.BodyHandlers.discarding()).statusCode();
    }
}
