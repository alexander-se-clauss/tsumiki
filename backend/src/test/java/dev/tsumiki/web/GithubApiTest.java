package dev.tsumiki.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.tsumiki.TestData;
import dev.tsumiki.user.UserView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Status codes, security and JSON of the GitHub repository endpoints. The test context has no
 * encryption key, so no request reaches GitHub; the connection rules are in GithubConnectionServiceTest.
 */
class GithubApiTest extends ApiTestSupport {

    private static final String REPOSITORIES = "/api/projects/APP/github/repositories";
    private static final String TOKEN = "github_pat_secret";

    @Autowired
    TestData data;

    long projectId;
    long connectionId;

    @BeforeEach
    void createProjectWithConnection() {
        projectId = data.project("APP");
        connectionId = data.githubConnection(projectId, 42, "acme/app");
    }

    @Test
    void onlyAdminsOfVisibleProjectsManageConnections() throws Exception {
        human("root", true);
        UserView member = human("member", false);
        human("outsider", false);
        UserView agent = agent("claude");
        data.member(projectId, member.id());
        data.member(projectId, agent.id());
        long foreign = data.githubConnection(data.project("OPS"), 43, "acme/ops");

        mvc.perform(get(REPOSITORIES)).andExpect(status().isUnauthorized());
        mvc.perform(login("member").send(get(REPOSITORIES))).andExpect(status().isForbidden());
        mvc.perform(bearer(get(REPOSITORIES), token(agent))).andExpect(status().isForbidden());
        mvc.perform(login("outsider").send(get(REPOSITORIES))).andExpect(status().isNotFound());
        mvc.perform(login("member").send(post(REPOSITORIES + "/" + connectionId + "/sync"))).andExpect(status().isForbidden());
        mvc.perform(login("outsider").send(post(REPOSITORIES + "/" + connectionId + "/sync"))).andExpect(status().isNotFound());
        Browser admin = login("root");
        mvc.perform(admin.send(delete(REPOSITORIES + "/" + foreign))).andExpect(status().isNotFound());
        mvc.perform(delete(REPOSITORIES + "/" + connectionId).session(admin.session())).andExpect(status().isForbidden());
    }

    @Test
    void listingAndDisconnectWorkWithoutAKeyWhileConnectingAndSyncingAreUnavailable() throws Exception {
        human("root", true);
        Browser admin = login("root");

        mvc.perform(admin.send(get(REPOSITORIES)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.configured").value(false))
                .andExpect(jsonPath("$.repositories[0].id").value(connectionId))
                .andExpect(jsonPath("$.repositories[0].repository").value("acme/app"))
                .andExpect(jsonPath("$.repositories[0].state").value("IMPORTING"))
                .andExpect(jsonPath("$.repositories[0].nextAttemptAt").isNotEmpty())
                .andExpect(jsonPath("$.repositories[0].errorCode").isEmpty())
                .andExpect(jsonPath("$.repositories[0].token").doesNotExist())
                .andExpect(jsonPath("$.repositories[0].tokenCiphertext").doesNotExist());
        mvc.perform(admin.send(post(REPOSITORIES)).content(body("acme/zoo", TOKEN)))
                .andExpect(status().isServiceUnavailable())
                .andExpect(content().string(not(containsString(TOKEN))));
        mvc.perform(admin.send(post(REPOSITORIES + "/" + connectionId + "/sync"))).andExpect(status().isServiceUnavailable());

        mvc.perform(admin.send(delete(REPOSITORIES + "/" + connectionId))).andExpect(status().isNoContent());
        mvc.perform(admin.send(get(REPOSITORIES)))
                .andExpect(jsonPath("$.repositories[0].state").value("DISCONNECTED"))
                .andExpect(jsonPath("$.repositories[0].nextAttemptAt").isEmpty());
    }

    @Test
    void rejectsMalformedRepositoriesAndBlankTokens() throws Exception {
        human("root", true);
        Browser admin = login("root");

        for (String repository : new String[] {"acme", "acme/app/pulls", "../app", "acme/..", "acme/app?x=1", "%2e%2e/app"}) {
            mvc.perform(admin.send(post(REPOSITORIES + "/test")).content(body(repository, TOKEN)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.repository").exists());
        }
        mvc.perform(admin.send(post(REPOSITORIES)).content(body("acme/app", " ")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.token").exists());
    }

    private static String body(String repository, String token) {
        return "{\"repository\":\"%s\",\"token\":\"%s\"}".formatted(repository, token);
    }
}
