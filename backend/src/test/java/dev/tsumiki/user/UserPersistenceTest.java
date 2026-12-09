package dev.tsumiki.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.tsumiki.PersistenceTest;
import dev.tsumiki.common.UserType;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

@PersistenceTest
class UserPersistenceTest {

    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

    @Autowired
    UserRepository users;

    @Test
    void findsUserByLoginIgnoringCase() {
        users.saveAndFlush(human("alice"));

        assertThat(users.findByLoginIgnoreCase("ALICE")).get()
                .extracting(UserEntity::getLogin).isEqualTo("alice");
    }

    @Test
    void rejectsLoginThatDiffersOnlyInCase() {
        users.saveAndFlush(human("alice"));

        assertThatThrownBy(() -> users.saveAndFlush(human("Alice")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rejectsAdminAgent() {
        UserEntity agent = new UserEntity("claude", "Claude", UserType.AGENT, NOW);
        agent.setAdmin(true);

        assertThatThrownBy(() -> users.saveAndFlush(agent))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rejectsHumanWithoutPasswordHash() {
        UserEntity human = new UserEntity("bob", "Bob", UserType.HUMAN, NOW);

        assertThatThrownBy(() -> users.saveAndFlush(human))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void storesAgentWithoutPassword() {
        UserEntity agent = users.saveAndFlush(new UserEntity("claude", "Claude", UserType.AGENT, NOW));

        assertThat(users.findById(agent.getId())).get()
                .extracting(UserEntity::getPasswordHash).isNull();
    }

    private static UserEntity human(String login) {
        UserEntity user = new UserEntity(login, login, UserType.HUMAN, NOW);
        user.setPasswordHash("hash");
        return user;
    }
}
