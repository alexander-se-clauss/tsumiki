package dev.tsumiki.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;

class CommentApiTest extends ApiTestSupport {

    @Test
    void addsEditsListsAndDeletesComments() throws Exception {
        human("alice", false);
        Browser browser = login("alice");
        mvc.perform(browser.send(post("/api/projects")).content("{\"key\":\"APP\",\"name\":\"App\"}"));
        mvc.perform(browser.send(post("/api/projects/APP/tickets")).content("{\"type\":\"TASK\",\"title\":\"Task\"}"));

        String created = mvc.perform(browser.send(post("/api/tickets/APP-1/comments")).content("{\"body\":\"Looks *good*\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.ticketKey").value("APP-1"))
                .andExpect(jsonPath("$.kind").value("USER"))
                .andExpect(jsonPath("$.author.login").value("alice"))
                .andExpect(jsonPath("$.body").value("Looks *good*"))
                .andReturn().getResponse().getContentAsString();
        int id = JsonPath.read(created, "$.id");

        mvc.perform(browser.send(post("/api/tickets/APP-1/comments")).content("{\"body\":\"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.body").exists());
        mvc.perform(browser.send(post("/api/tickets/APP-1/comments")).content("{\"body\":\"%s\"}".formatted("x".repeat(200_001))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.body").exists());
        mvc.perform(browser.send(patch("/api/comments/" + id)).content("{\"body\":\"Edited\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.body").value("Edited"));
        mvc.perform(browser.send(get("/api/tickets/APP-1/comments")))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].body").value("Edited"));
        mvc.perform(browser.send(delete("/api/comments/" + id))).andExpect(status().isNoContent());
        mvc.perform(browser.send(delete("/api/comments/" + id))).andExpect(status().isNotFound());
    }

    @Test
    void listsActivityOfAllTicketsNewestFirstForMembersOnly() throws Exception {
        human("alice", false);
        human("bob", false);
        Browser browser = login("alice");
        mvc.perform(browser.send(post("/api/projects")).content("{\"key\":\"APP\",\"name\":\"App\"}"));
        mvc.perform(browser.send(post("/api/projects")).content("{\"key\":\"OTHER\",\"name\":\"Other\"}"));
        mvc.perform(browser.send(post("/api/projects/APP/tickets")).content("{\"type\":\"TASK\",\"title\":\"Task\"}"));
        mvc.perform(browser.send(post("/api/projects/APP/tickets")).content("{\"type\":\"BUG\",\"title\":\"Bug\"}"));
        mvc.perform(browser.send(post("/api/projects/OTHER/tickets")).content("{\"type\":\"TASK\",\"title\":\"Other\"}"));
        mvc.perform(browser.send(post("/api/tickets/APP-1/comments")).content("{\"body\":\"First\"}"));
        mvc.perform(browser.send(patch("/api/tickets/APP-2")).content("{\"status\":\"REVIEW\"}"));
        mvc.perform(browser.send(post("/api/tickets/APP-1/comments")).content("{\"body\":\"Last\"}"));
        mvc.perform(browser.send(post("/api/tickets/OTHER-1/comments")).content("{\"body\":\"Elsewhere\"}"));

        mvc.perform(browser.send(get("/api/projects/APP/activity?size=2")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].ticket.key").value("APP-1"))
                .andExpect(jsonPath("$.items[0].comment.kind").value("USER"))
                .andExpect(jsonPath("$.items[0].comment.body").value("Last"))
                .andExpect(jsonPath("$.items[1].ticket.key").value("APP-2"))
                .andExpect(jsonPath("$.items[1].ticket.type").value("BUG"))
                .andExpect(jsonPath("$.items[1].ticket.title").value("Bug"))
                .andExpect(jsonPath("$.items[1].comment.kind").value("SYSTEM"))
                .andExpect(jsonPath("$.items[1].comment.author.login").value("alice"));
        mvc.perform(browser.send(get("/api/projects/APP/activity?size=2&page=1")))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].comment.body").value("First"));

        mvc.perform(login("bob").send(get("/api/projects/APP/activity"))).andExpect(status().isNotFound());
    }
}
