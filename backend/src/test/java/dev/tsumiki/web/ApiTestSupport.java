package dev.tsumiki.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.tsumiki.IntegrationTest;
import dev.tsumiki.auth.ApiTokenService;
import dev.tsumiki.common.Actor;
import dev.tsumiki.common.UserType;
import dev.tsumiki.user.CreateUserCommand;
import dev.tsumiki.user.UpdateUserCommand;
import dev.tsumiki.user.UserService;
import dev.tsumiki.user.UserView;
import jakarta.servlet.http.Cookie;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

/**
 * Base for REST tests: full context, MockMvc through the security filter chain, rolled back per
 * test. Acts like a browser (session + XSRF cookie/header) or an agent (bearer token).
 */
@IntegrationTest
@AutoConfigureMockMvc
@Transactional
abstract class ApiTestSupport {

    static final String PASSWORD = "secret-password";
    static final String XSRF_HEADER = "X-XSRF-TOKEN";

    /** Admin actor for test setup through the services. */
    private static final Actor SYSTEM = new Actor(0, "system", UserType.HUMAN, true);

    @Autowired
    MockMvc mvc;

    @Autowired
    UserService userService;

    @Autowired
    ApiTokenService tokenService;

    UserView human(String login, boolean admin) {
        return userService.create(SYSTEM, new CreateUserCommand(login, login, UserType.HUMAN, PASSWORD, admin));
    }

    UserView agent(String login) {
        return userService.create(SYSTEM, new CreateUserCommand(login, login, UserType.AGENT, null, false));
    }

    void deactivate(UserView user) {
        userService.update(SYSTEM, user.id(), new UpdateUserCommand(null, false, null, null));
    }

    String token(UserView user) {
        return tokenService.create(SYSTEM, user.id(), "test").token();
    }

    /** The XSRF cookie a browser receives with its first response. */
    Cookie xsrfCookie() throws Exception {
        return mvc.perform(get("/api/auth/me")).andReturn().getResponse().getCookie("XSRF-TOKEN");
    }

    MvcResult loginRequest(String login, String password) throws Exception {
        Cookie xsrf = xsrfCookie();
        return mvc.perform(post("/api/auth/login")
                        .cookie(xsrf).header(XSRF_HEADER, xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"login\":\"%s\",\"password\":\"%s\"}".formatted(login, password)))
                .andReturn();
    }

    Browser login(String login) throws Exception {
        MvcResult result = loginRequest(login, PASSWORD);
        status().isOk().match(result);
        return new Browser((MockHttpSession) result.getRequest().getSession(false),
                result.getResponse().getCookie("XSRF-TOKEN"));
    }

    static MockHttpServletRequestBuilder bearer(MockHttpServletRequestBuilder request, String token) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    /** A logged-in browser that sends its XSRF token back as cookie and header. */
    record Browser(MockHttpSession session, Cookie xsrf) {

        MockHttpServletRequestBuilder send(MockHttpServletRequestBuilder request) {
            return request.session(session).cookie(xsrf).header(XSRF_HEADER, xsrf.getValue())
                    .contentType(MediaType.APPLICATION_JSON);
        }
    }
}
