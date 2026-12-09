package dev.tsumiki.project;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tsumiki.IntegrationTest;
import dev.tsumiki.TestData;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class ProjectServiceTest {

    @Autowired
    ProjectService projectService;

    @Autowired
    TestData data;

    @Autowired
    JdbcClient jdbc;

    @Test
    void isActiveMemberOnlyForActiveMembers() {
        long projectId = data.project("APP");
        long active = data.human("alice");
        long inactive = data.agent("claude");
        long outsider = data.human("bob");
        data.member(projectId, active);
        data.member(projectId, inactive);
        jdbc.sql("update app_user set active = false where id = ?").param(inactive).update();

        assertThat(projectService.isActiveMember("APP", active)).isTrue();
        assertThat(projectService.isActiveMember("APP", inactive)).isFalse();
        assertThat(projectService.isActiveMember("APP", outsider)).isFalse();
    }
}
