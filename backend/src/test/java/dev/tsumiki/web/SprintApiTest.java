package dev.tsumiki.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SprintApiTest extends ApiTestSupport {

    Browser browser;

    @BeforeEach
    void createProject() throws Exception {
        human("alice", false);
        browser = login("alice");
        mvc.perform(browser.send(post("/api/projects")).content("{\"key\":\"APP\",\"name\":\"App\"}"));
    }

    @Test
    void createsUpdatesStartsAndCompletesSprint() throws Exception {
        long id = create("{\"name\":\"Sprint 1\",\"startDate\":\"2026-01-05\",\"endDate\":\"2026-01-19\"}");

        mvc.perform(browser.send(patch("/api/sprints/" + id)).content("{\"goal\":\"Ship\",\"endDate\":null}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.goal").value("Ship"))
                .andExpect(jsonPath("$.startDate").value("2026-01-05"))
                .andExpect(jsonPath("$.endDate").isEmpty());
        mvc.perform(browser.send(post("/api/sprints/" + id + "/start")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("ACTIVE"));
        mvc.perform(browser.send(post("/api/sprints/" + id + "/complete")).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.moveOpenTo").exists());
        long next = create("{\"name\":\"Sprint 2\"}");
        mvc.perform(browser.send(post("/api/sprints/" + id + "/complete")).content("{\"moveOpenTo\":" + next + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("CLOSED"));
        mvc.perform(browser.send(get("/api/projects/APP/sprints").param("state", "PLANNED")))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("Sprint 2"));
    }

    @Test
    void rejectsInvalidDatesAndDeletesPlannedSprint() throws Exception {
        mvc.perform(browser.send(post("/api/projects/APP/sprints"))
                        .content("{\"name\":\"Sprint\",\"startDate\":\"2026-12-14\",\"endDate\":\"2026-12-01\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.endDate").exists());
        long id = create("{\"name\":\"Sprint\"}");

        mvc.perform(browser.send(delete("/api/sprints/" + id))).andExpect(status().isNoContent());
        mvc.perform(browser.send(post("/api/sprints/" + id + "/start"))).andExpect(status().isNotFound());
    }

    private long create(String body) throws Exception {
        String created = mvc.perform(browser.send(post("/api/projects/APP/sprints")).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.state").value("PLANNED"))
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(created, "$.id")).longValue();
    }
}
