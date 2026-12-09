package dev.tsumiki.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.tsumiki.user.UserView;
import jakarta.servlet.http.Cookie;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class AuthApiTest extends ApiTestSupport {

    @Test
    void loginStartsSessionWithNewCsrfToken() throws Exception {
        human("alice", false);
        Cookie initialXsrf = xsrfCookie();

        Browser browser = login("alice");

        assertThat(browser.xsrf().getValue()).isNotEqualTo(initialXsrf.getValue());
        mvc.perform(browser.send(get("/api/auth/me")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.login").value("alice"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void loginFailsForWrongPasswordAndInactiveUser() throws Exception {
        UserView alice = human("alice", false);
        assertThat(loginRequest("alice", "wrong-password").getResponse().getStatus()).isEqualTo(401);

        deactivate(alice);
        assertThat(loginRequest("alice", PASSWORD).getResponse().getStatus()).isEqualTo(401);
    }

    @Test
    void meWorksWithBearerToken() throws Exception {
        String token = token(agent("claude"));

        mvc.perform(bearer(get("/api/auth/me"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.login").value("claude"));
    }

    @Test
    void logoutEndsSession() throws Exception {
        human("alice", false);
        Browser browser = login("alice");

        mvc.perform(browser.send(post("/api/auth/logout"))).andExpect(status().isNoContent());

        assertThat(browser.session().isInvalid()).isTrue();
    }

    @Test
    void sessionOfDeactivatedUserIsRejected() throws Exception {
        UserView alice = human("alice", false);
        Browser browser = login("alice");

        deactivate(alice);

        mvc.perform(browser.send(get("/api/auth/me"))).andExpect(status().isUnauthorized());
    }

    @Test
    void sessionPostNeedsCsrfToken() throws Exception {
        human("alice", false);
        Browser browser = login("alice");
        String body = "{\"currentPassword\":\"%s\",\"newPassword\":\"another-password\"}".formatted(PASSWORD);

        mvc.perform(post("/api/auth/password").session(browser.session()).cookie(browser.xsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
        mvc.perform(browser.send(post("/api/auth/password")).content(body))
                .andExpect(status().isNoContent());
    }

    @Test
    void bearerPostNeedsNoCsrfToken() throws Exception {
        String token = token(human("alice", false));

        mvc.perform(bearer(post("/api/auth/password"), token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"%s\",\"newPassword\":\"another-password\"}".formatted(PASSWORD)))
                .andExpect(status().isNoContent());
    }

    @Test
    void apiRequiresAuthentication() throws Exception {
        Cookie xsrf = xsrfCookie();
        for (MockHttpServletRequestBuilder request : List.of(get("/api/auth/me"), get("/api/users"),
                patch("/api/users/1"), delete("/api/tokens/1"), get("/mcp"))) {
            MvcResult result = mvc.perform(request.cookie(xsrf).header(XSRF_HEADER, xsrf.getValue()))
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andReturn();
            assertThat(result.getResponse().getHeader("Location")).isNull();
        }
    }

    @Test
    void sendsSecurityHeadersWithTheSpa() throws Exception {
        mvc.perform(get("/"))
                .andExpect(header().string("Content-Security-Policy", containsString("script-src 'self'")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Referrer-Policy", "same-origin"));
    }
}
