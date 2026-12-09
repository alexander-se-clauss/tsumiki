package dev.tsumiki.auth;

import dev.tsumiki.user.UserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** Creates the first admin from {@code TSUMIKI_ADMIN_LOGIN} and {@code TSUMIKI_ADMIN_PASSWORD} if no user exists. */
@Slf4j
@Component
class AdminBootstrap implements ApplicationRunner {

    private final UserService userService;
    private final String login;
    private final String password;

    AdminBootstrap(UserService userService,
            @Value("${tsumiki.admin.login:}") String login,
            @Value("${tsumiki.admin.password:}") String password) {
        this.userService = userService;
        this.login = login;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (userService.hasUsers()) {
            return;
        }
        if (login.isBlank() || password.isEmpty()) {
            log.warn("No users exist and TSUMIKI_ADMIN_LOGIN / TSUMIKI_ADMIN_PASSWORD are not set: nobody can log in.");
            return;
        }
        userService.bootstrapAdmin(login, password);
        log.info("Created admin user '{}'", login);
    }
}
