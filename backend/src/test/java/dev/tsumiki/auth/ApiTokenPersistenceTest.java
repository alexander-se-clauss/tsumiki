package dev.tsumiki.auth;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tsumiki.PersistenceTest;
import dev.tsumiki.TestData;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

@PersistenceTest
class ApiTokenPersistenceTest {

    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

    @Autowired
    ApiTokenRepository tokens;

    @Autowired
    TestData testData;

    @Test
    void findsTokenByHash() {
        long agentId = testData.agent("claude");
        String hash = "a".repeat(64);
        tokens.saveAndFlush(new ApiTokenEntity(agentId, "laptop", "tsk_abcd", hash, NOW));

        assertThat(tokens.findByTokenHash(hash)).get()
                .extracting(ApiTokenEntity::getUserId).isEqualTo(agentId);
    }
}
