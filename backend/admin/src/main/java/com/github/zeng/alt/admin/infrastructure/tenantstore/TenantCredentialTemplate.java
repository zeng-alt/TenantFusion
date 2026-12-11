package com.github.zeng.alt.admin.infrastructure.tenantstore;

import org.springframework.modulith.NamedInterface;
import com.github.zeng.alt.api.exception.BaseException;
import io.vavr.control.Try;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * 使用独立持久化主密钥加解密数据库密码。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@NamedInterface("tenantstore")
public class TenantCredentialTemplate {
    private final SecretKey key;
    private final SecureRandom random = new SecureRandom();

    public TenantCredentialTemplate(Path keyFile) {
        this.key = Try.of(() -> {
            if (Files.exists(keyFile)) {
                return new SecretKeySpec(Files.readAllBytes(keyFile), "AES");
            }
            Files.createDirectories(keyFile.toAbsolutePath().getParent());
            final var generator = KeyGenerator.getInstance("AES");
            generator.init(256);
            final SecretKey generated = generator.generateKey();
            Files.write(keyFile, generated.getEncoded(), StandardOpenOption.CREATE_NEW);
            Files.setPosixFilePermissions(keyFile, PosixFilePermissions.fromString("rw-------"));
            return generated;
        }).getOrElseThrow(failure -> new BaseException("数据源主密钥不可用，请检查密钥文件配置"));
    }

    public String encrypt(String plaintext) {
        if (plaintext.isEmpty()) {
            return "";
        }
        return Try.of(() -> {
            final byte[] nonce = new byte[12];
            random.nextBytes(nonce);
            final Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(128, nonce));
            final byte[] encrypted = cipher.doFinal(plaintext.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(ByteBuffer.allocate(nonce.length + encrypted.length)
                    .put(nonce).put(encrypted).array());
        }).getOrElseThrow(failure -> new BaseException("数据源密码加密失败"));
    }

    public String decrypt(String encrypted) {
        if (encrypted.isEmpty()) {
            return "";
        }
        return Try.of(() -> {
            final var buffer = ByteBuffer.wrap(Base64.getDecoder().decode(encrypted));
            final byte[] nonce = new byte[12];
            buffer.get(nonce);
            final byte[] ciphertext = new byte[buffer.remaining()];
            buffer.get(ciphertext);
            final Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, nonce));
            return new String(cipher.doFinal(ciphertext), java.nio.charset.StandardCharsets.UTF_8);
        }).getOrElseThrow(failure -> new BaseException("数据源密码解密失败，请检查原主密钥文件"));
    }
}
