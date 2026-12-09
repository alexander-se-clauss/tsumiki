package dev.tsumiki.web;

import static org.hamcrest.Matchers.contains;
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
import org.springframework.test.web.servlet.ResultActions;

class ProjectApiTest extends ApiTestSupport {

    UserView alice;
    Browser browser;

    @BeforeEach
    void logInAsAlice() throws Exception {
        alice = human("alice", false);
        browser = login("alice");
    }

    @Test
    void createsListsGetsUpdatesAndDeletesProject() throws Exception {
        create("{\"key\":\"APP\",\"name\":\"My App\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.key").value("APP"))
                .andExpect(jsonPath("$.description").value(""))
                .andExpect(jsonPath("$.createdAt").exists());
        create("{\"key\":\"API\",\"name\":\"Api\"}").andExpect(status().isCreated());

        mvc.perform(browser.send(get("/api/projects")))
                .andExpect(jsonPath("$[*].key", contains("API", "APP")));
        mvc.perform(browser.send(get("/api/projects/APP/members")))
                .andExpect(jsonPath("$[*].login", contains("alice")));

        mvc.perform(browser.send(patch("/api/projects/APP")).content("{\"key\":\"NEW\",\"description\":\"Notes\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.key").value("APP"))
                .andExpect(jsonPath("$.name").value("My App"))
                .andExpect(jsonPath("$.description").value("Notes"));
        mvc.perform(browser.send(get("/api/projects/APP")))
                .andExpect(jsonPath("$.description").value("Notes"));

        human("root", true);
        Browser admin = login("root");
        mvc.perform(admin.send(delete("/api/projects/APP"))).andExpect(status().isNoContent());
        mvc.perform(browser.send(get("/api/projects/APP"))).andExpect(status().isNotFound());
    }

    @Test
    void rejectsInvalidAndDuplicateKey() throws Exception {
        create("{\"key\":\"app\",\"name\":\"App\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.key").exists());
        create("{\"key\":\"APP\",\"name\":\"App\"}").andExpect(status().isCreated());
        create("{\"key\":\"APP\",\"name\":\"Other\"}").andExpect(status().isConflict());
    }

    @Test
    void agentCannotCreateProject() throws Exception {
        String token = token(agent("claude"));

        mvc.perform(bearer(post("/api/projects"), token).contentType("application/json")
                        .content("{\"key\":\"APP\",\"name\":\"App\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void nonMemberGetsNotFoundForProjectAndSubResources() throws Exception {
        create("{\"key\":\"APP\",\"name\":\"App\"}");
        String token = token(agent("claude"));

        mvc.perform(bearer(get("/api/projects"), token)).andExpect(jsonPath("$").isEmpty());
        mvc.perform(bearer(get("/api/projects/APP"), token)).andExpect(status().isNotFound());
        mvc.perform(bearer(patch("/api/projects/APP"), token).contentType("application/json").content("{\"name\":\"X\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(bearer(get("/api/projects/APP/members"), token)).andExpect(status().isNotFound());
        mvc.perform(bearer(put("/api/projects/APP/members/" + alice.id()), token)).andExpect(status().isNotFound());
    }

    @Test
    void onlyAdminDeletes() throws Exception {
        create("{\"key\":\"APP\",\"name\":\"App\"}");

        mvc.perform(browser.send(delete("/api/projects/APP"))).andExpect(status().isForbidden());
    }

    @Test
    void adminSeesAllProjectsAndActsAsMember() throws Exception {
        create("{\"key\":\"APP\",\"name\":\"App\"}");
        UserView bob = human("bob", false);
        human("root", true);
        Browser admin = login("root");

        mvc.perform(admin.send(get("/api/projects"))).andExpect(jsonPath("$[*].key", contains("APP")));
        mvc.perform(admin.send(get("/api/projects/APP"))).andExpect(status().isOk());
        mvc.perform(admin.send(put("/api/projects/APP/members/" + bob.id()))).andExpect(status().isNoContent());
        mvc.perform(admin.send(get("/api/projects/APP/members")))
                .andExpect(jsonPath("$[*].login", contains("alice", "bob")));
    }

    @Test
    void managesMembers() throws Exception {
        create("{\"key\":\"APP\",\"name\":\"App\"}");
        UserView claude = agent("claude");
        String token = token(claude);

        mvc.perform(browser.send(put("/api/projects/APP/members/" + claude.id()))).andExpect(status().isNoContent());
        mvc.perform(browser.send(put("/api/projects/APP/members/" + claude.id()))).andExpect(status().isNoContent());
        mvc.perform(bearer(get("/api/projects/APP/members"), token))
                .andExpect(jsonPath("$[*].login", contains("alice", "claude")))
                .andExpect(jsonPath("$[1].type").value("AGENT"))
                .andExpect(jsonPath("$[1].active").value(true));

        mvc.perform(browser.send(delete("/api/projects/APP/members/" + claude.id()))).andExpect(status().isNoContent());
        mvc.perform(browser.send(delete("/api/projects/APP/members/" + claude.id()))).andExpect(status().isNoContent());
        mvc.perform(bearer(get("/api/projects/APP"), token)).andExpect(status().isNotFound());
    }

    @Test
    void rejectsUnknownOrInactiveMember() throws Exception {
        create("{\"key\":\"APP\",\"name\":\"App\"}");
        UserView bob = human("bob", false);
        deactivate(bob);

        mvc.perform(browser.send(put("/api/projects/APP/members/999999"))).andExpect(status().isNotFound());
        mvc.perform(browser.send(put("/api/projects/APP/members/" + bob.id())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.userId").exists());
    }

    private ResultActions create(String body) throws Exception {
        return mvc.perform(browser.send(post("/api/projects")).content(body));
    }
}
