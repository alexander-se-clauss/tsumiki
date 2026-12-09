package dev.tsumiki.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import dev.tsumiki.TestData;
import dev.tsumiki.user.UserView;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class TokenApiTest extends ApiTestSupport {

    @Autowired
    TestData testData;

    @Test
    void tokenLifecycle() throws Exception {
        human("root", true);
        UserView claude = agent("claude");
        Browser admin = login("root");

        String body = mvc.perform(admin.send(post("/api/users/" + claude.id() + "/tokens")).content("{\"name\":\"laptop\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String secret = JsonPath.read(body, "$.token");
        int tokenId = JsonPath.read(body, "$.view.id");
        assertThat(secret).startsWith("tsk_");
        assertThat(testData.count("api_token", "token_hash = ?", secret)).isZero();

        mvc.perform(bearer(get("/api/auth/me"), secret)).andExpect(status().isOk());
        mvc.perform(admin.send(get("/api/users/" + claude.id() + "/tokens")))
                .andExpect(jsonPath("$[0].lastUsedAt").exists())
                .andExpect(jsonPath("$[0].token").doesNotExist());

        mvc.perform(admin.send(delete("/api/tokens/" + tokenId))).andExpect(status().isNoContent());
        mvc.perform(bearer(get("/api/auth/me"), secret)).andExpect(status().isUnauthorized());
    }

    @Test
    void tokenOfDeactivatedUserIsRejected() throws Exception {
        UserView claude = agent("claude");
        String secret = token(claude);

        deactivate(claude);

        mvc.perform(bearer(get("/api/auth/me"), secret)).andExpect(status().isUnauthorized());
    }
}
