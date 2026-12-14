package dev.tsumiki.github;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Encrypts GitHub tokens with AES-256-GCM under the key from {@code TSUMIKI_GITHUB_ENCRYPTION_KEY}
 * (Base64, 32 bytes), a fresh 12-byte nonce per encryption and the project and GitHub repository ID
 * as authenticated data, so a ciphertext cannot be moved to another connection. A missing or
 * invalid key disables GitHub connections but not the application; no key is ever generated.
 */
@Slf4j
@Component
class TokenCipher {

    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int KEY_BYTES = 32;
    private static final int NONCE_BYTES = 12;
    private static final int TAG_BITS = 128;

    private final SecretKey key;
    private final SecureRandom random = new SecureRandom();

    TokenCipher(@Value("${tsumiki.github.encryption-key:}") String encodedKey) {
        this.key = parse(encodedKey);
    }

    /** Whether a usable key is configured. */
    boolean configured() {
        return key != null;
    }

    Encrypted encrypt(long projectId, long repositoryId, String token) {
        byte[] nonce = new byte[NONCE_BYTES];
        random.nextBytes(nonce);
        byte[] ciphertext = apply(Cipher.ENCRYPT_MODE, projectId, repositoryId, nonce,
                token.getBytes(StandardCharsets.UTF_8));
        return new Encrypted(nonce, ciphertext);
    }

    /** The token; {@link ErrorCode#KEY} if there is no key or the ciphertext was not made with it for this connection. */
    String decrypt(long projectId, long repositoryId, Encrypted encrypted) {
        return new String(apply(Cipher.DECRYPT_MODE, projectId, repositoryId, encrypted.nonce(), encrypted.ciphertext()),
                StandardCharsets.UTF_8);
    }

    private byte[] apply(int mode, long projectId, long repositoryId, byte[] nonce, byte[] input) {
        if (key == null) {
            throw new GithubException(ErrorCode.KEY);
        }
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(mode, key, new GCMParameterSpec(TAG_BITS, nonce));
            cipher.updateAAD(ByteBuffer.allocate(2 * Long.BYTES).putLong(projectId).putLong(repositoryId).array());
            return cipher.doFinal(input);
        } catch (GeneralSecurityException e) {
            throw new GithubException(ErrorCode.KEY);
        }
    }

    private static SecretKey parse(String encodedKey) {
        if (encodedKey.isBlank()) {
            log.info("TSUMIKI_GITHUB_ENCRYPTION_KEY is not set, GitHub connections are disabled");
            return null;
        }
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(encodedKey.strip());
        } catch (IllegalArgumentException e) {
            bytes = new byte[0];
        }
        if (bytes.length != KEY_BYTES) {
            log.warn("TSUMIKI_GITHUB_ENCRYPTION_KEY is not a Base64-encoded 32-byte key, GitHub connections are disabled");
            return null;
        }
        return new SecretKeySpec(bytes, "AES");
    }

    /** A token encrypted for one connection. */
    record Encrypted(byte[] nonce, byte[] ciphertext) {
    }
}
