package com.github.zeng.alt.feign.security;

import io.vavr.control.Try;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * 生成高熵服务凭据并在服务端比较其摘要。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
final class ServiceCredentialHelper {
    private static final SecureRandom RANDOM = new SecureRandom();

    private ServiceCredentialHelper() {
    }

    static String hash(String credential) {
        return Try.of(() -> HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(credential.getBytes(StandardCharsets.UTF_8))))
                .getOrElseThrow(failure -> new IllegalStateException("SHA-256 is unavailable", failure));
    }

    static boolean matches(String expected, String credential) {
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), hash(credential).getBytes(StandardCharsets.UTF_8));
    }

    static String generate() {
        final byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
