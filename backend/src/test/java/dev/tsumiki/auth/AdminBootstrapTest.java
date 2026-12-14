package dev.tsumiki.auth;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tsumiki.IntegrationTest;
import dev.tsumiki.TestData;
import dev.tsumiki.user.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class AdminBootstrapTest {

    @Autowired
    UserService userService;

    @Autowired
    TestData testData;

    @Test
    void createsAdminExactlyOnce() {
        AdminBootstrap bootstrap = new AdminBootstrap(userService, "boss", "boss-password");

        bootstrap.run(new DefaultApplicationArguments());
        bootstrap.run(new DefaultApplicationArguments());

        assertThat(testData.count("app_user", "true")).isOne();
        assertThat(userService.checkCredentials("boss", "boss-password")).get()
                .satisfies(boss -> assertThat(boss.admin()).isTrue());
    }

    @Test
    void createsAdminWhenOnlyTheGithubAuthorExists() {
        userService.githubAuthor();

        new AdminBootstrap(userService, "boss", "boss-password").run(new DefaultApplicationArguments());

        assertThat(userService.checkCredentials("boss", "boss-password")).isPresent();
    }
}
