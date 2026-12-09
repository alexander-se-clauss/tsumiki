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
}
