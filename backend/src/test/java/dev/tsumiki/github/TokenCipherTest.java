package dev.tsumiki.github;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TokenCipherTest {

    static final String KEY = Base64.getEncoder().encodeToString(new byte[32]);
    private static final String TOKEN = "github_pat_secret";

    private final TokenCipher cipher = new TokenCipher(KEY);

    @Test
    void encryptsWithFreshNoncesAndRejectsTamperingAndOtherConnections() {
        TokenCipher.Encrypted first = cipher.encrypt(1, 42, TOKEN);
        TokenCipher.Encrypted second = cipher.encrypt(1, 42, TOKEN);

        assertThat(first.nonce()).hasSize(12).isNotEqualTo(second.nonce());
        assertThat(new String(first.ciphertext(), StandardCharsets.ISO_8859_1)).doesNotContain(TOKEN);
        assertThat(cipher.decrypt(1, 42, first)).isEqualTo(TOKEN);

        byte[] tampered = Arrays.copyOf(first.ciphertext(), first.ciphertext().length);
        tampered[0] ^= 1;
        assertKeyFailure(() -> cipher.decrypt(1, 42, new TokenCipher.Encrypted(first.nonce(), tampered)));
        assertKeyFailure(() -> cipher.decrypt(2, 42, first));
        assertKeyFailure(() -> cipher.decrypt(1, 43, first));
        byte[] otherKey = new byte[32];
        otherKey[0] = 1;
        assertKeyFailure(() -> new TokenCipher(Base64.getEncoder().encodeToString(otherKey)).decrypt(1, 42, first));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "not base64!", "AAAAAAAAAAAAAAAAAAAAAA=="})
    void missingOrInvalidKeyDisablesEncryption(String key) {
        TokenCipher disabled = new TokenCipher(key);

        assertThat(disabled.configured()).isFalse();
        assertKeyFailure(() -> disabled.encrypt(1, 42, TOKEN));
    }

    private static void assertKeyFailure(Runnable action) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(GithubException.class,
                e -> assertThat(e.code()).isEqualTo(ErrorCode.KEY));
    }
}
