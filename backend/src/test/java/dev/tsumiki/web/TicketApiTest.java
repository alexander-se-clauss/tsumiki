package dev.tsumiki.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.tsumiki.user.UserView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class TicketApiTest extends ApiTestSupport {

    UserView claude;
    Browser browser;

    @BeforeEach
    void createProjectWithAgentMember() throws Exception {
        human("alice", false);
        claude = agent("claude");
        browser = login("alice");
        mvc.perform(browser.send(post("/api/projects")).content("{\"key\":\"APP\",\"name\":\"App\"}"))
                .andExpect(status().isCreated());
        mvc.perform(browser.send(put("/api/projects/APP/members/" + claude.id()))).andExpect(status().isNoContent());
    }

    @Test
    void createsUpdatesMovesAndDeletesTicketWithSession() throws Exception {
        mvc.perform(browser.send(post("/api/projects/APP/tickets"))
                        .content("{\"type\":\"TASK\",\"title\":\"Fix login\",\"description\":\"- [x] a\\n- [ ] b\",\"assigneeId\":%d}"
                                .formatted(claude.id())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.key").value("APP-1"))
                .andExpect(jsonPath("$.assignee.login").value("claude"))
                .andExpect(jsonPath("$.reporter.login").value("alice"))
                .andExpect(jsonPath("$.epic").isEmpty())
                .andExpect(jsonPath("$.sprintId").isEmpty())
                .andExpect(jsonPath("$.version").value(0))
                .andExpect(jsonPath("$.commentCount").value(0))
                .andExpect(jsonPath("$.pullRequests.length()").value(0))
                .andExpect(jsonPath("$.pullRequestState").isEmpty())
                .andExpect(jsonPath("$.checklist.done").value(1))
                .andExpect(jsonPath("$.checklist.total").value(2));

        mvc.perform(browser.send(patch("/api/tickets/APP-1")).content("{\"priority\":\"HIGH\"}"))
                .andExpect(jsonPath("$.assignee.login").value("claude"))
                .andExpect(jsonPath("$.priority").value("HIGH"));
        mvc.perform(browser.send(patch("/api/tickets/APP-1")).content("{\"assigneeId\":null,\"version\":0}"))
                .andExpect(status().isConflict());
        mvc.perform(browser.send(patch("/api/tickets/APP-1")).content("{\"assigneeId\":null}"))
                .andExpect(jsonPath("$.assignee").isEmpty())
                .andExpect(jsonPath("$.commentCount").value(1));

        mvc.perform(browser.send(post("/api/tickets/APP-1/move")).content("{\"status\":\"DONE\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.sprintId").exists());
        mvc.perform(browser.send(post("/api/tickets/APP-1/move")).content("{\"sprintId\":null,\"status\":\"DONE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DONE"));

        mvc.perform(browser.send(post("/api/projects/APP/tickets"))
                .content("{\"type\":\"EPIC\",\"title\":\"Login\",\"description\":\"Long\"}"));
        mvc.perform(browser.send(get("/api/projects/APP/epics")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].key").value("APP-2"))
                .andExpect(jsonPath("$[0].description").value(""))
                .andExpect(jsonPath("$[0].checklist").isEmpty())
                .andExpect(jsonPath("$[0].progress.total").value(0));

        mvc.perform(browser.send(delete("/api/tickets/APP-1"))).andExpect(status().isNoContent());
        mvc.perform(browser.send(get("/api/tickets/APP-1"))).andExpect(status().isNotFound());
    }

    @Test
    void rejectsInvalidInputWithFieldErrors() throws Exception {
        mvc.perform(browser.send(post("/api/projects/APP/tickets")).content("{\"type\":\"TASK\",\"title\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.title").exists());
        mvc.perform(browser.send(post("/api/projects/APP/tickets")).content("{\"type\":\"TASK\",\"title\":\"T\",\"sprintId\":999999}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.sprintId").exists());
        mvc.perform(browser.send(get("/api/projects/APP/tickets").param("size", "201")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.size").exists());
    }

    @Test
    void agentListsAndFetchesNextTicketWithBearerToken() throws Exception {
        String token = token(claude);
        mvc.perform(bearer(get("/api/tickets/next"), token)).andExpect(status().isNoContent());
        mvc.perform(bearer(post("/api/projects/APP/tickets"), token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"BUG\",\"title\":\"Crash\",\"status\":\"ANALYSIS\",\"assigneeId\":%d}"
                                .formatted(claude.id())))
                .andExpect(status().isCreated());

        mvc.perform(bearer(get("/api/projects/APP/tickets"), token)
                        .param("assignee", "me").param("status", "ANALYSIS", "IN_PROGRESS"))
                .andExpect(jsonPath("$.items[0].key").value("APP-1"))
                .andExpect(jsonPath("$.items[0].pullRequestState").isEmpty())
                .andExpect(jsonPath("$.items[0].pullRequests").doesNotExist())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(50))
                .andExpect(jsonPath("$.total").value(1));
        mvc.perform(bearer(get("/api/tickets/next").param("project", "APP"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.key").value("APP-1"));
    }
}
