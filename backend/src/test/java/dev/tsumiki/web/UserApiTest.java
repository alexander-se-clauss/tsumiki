package dev.tsumiki.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.tsumiki.user.UserView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

class UserApiTest extends ApiTestSupport {

    UserView root;
    Browser admin;

    @BeforeEach
    void logInAsAdmin() throws Exception {
        root = human("root", true);
        admin = login("root");
    }

    @Test
    void adminCreatesHumanAndAgent() throws Exception {
        createUser("{\"login\":\"bob\",\"name\":\"Bob\",\"type\":\"HUMAN\",\"password\":\"bob-password\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("HUMAN"))
                .andExpect(jsonPath("$.active").value(true));
        createUser("{\"login\":\"claude\",\"name\":\"Claude\",\"type\":\"AGENT\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("AGENT"));
    }

    @Test
    void rejectsInvalidUsers() throws Exception {
        createUser("{\"login\":\"bob\",\"name\":\"Bob\",\"type\":\"HUMAN\",\"password\":\"short\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.password").exists());
        createUser("{\"login\":\"ROOT\",\"name\":\"Root\",\"type\":\"AGENT\"}")
                .andExpect(status().isConflict());
        createUser("{\"login\":\"claude\",\"name\":\"Claude\",\"type\":\"AGENT\",\"password\":\"agent-password\"}")
                .andExpect(status().isBadRequest());
        createUser("{\"login\":\"claude\",\"name\":\"Claude\",\"type\":\"AGENT\",\"admin\":true}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void nonAdminCannotManageUsersOrTokens() throws Exception {
        UserView claude = agent("claude");
        String token = token(claude);

        mvc.perform(bearer(post("/api/users"), token).contentType("application/json")
                        .content("{\"login\":\"x\",\"name\":\"X\",\"type\":\"AGENT\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(bearer(post("/api/users/" + claude.id() + "/tokens"), token).contentType("application/json")
                        .content("{\"name\":\"mine\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCannotLockThemselvesOut() throws Exception {
        mvc.perform(admin.send(patch("/api/users/" + root.id())).content("{\"active\":false}"))
                .andExpect(status().isConflict());
        mvc.perform(admin.send(patch("/api/users/" + root.id())).content("{\"admin\":false}"))
                .andExpect(status().isConflict());
    }

    private ResultActions createUser(String body) throws Exception {
        return mvc.perform(admin.send(post("/api/users")).content(body));
    }
}
