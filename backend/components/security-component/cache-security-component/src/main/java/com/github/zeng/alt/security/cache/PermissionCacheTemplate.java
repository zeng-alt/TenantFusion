package com.github.zeng.alt.security.cache;

import com.github.zeng.alt.storage.CacheStringOperations;
import io.vavr.control.Option;
import io.vavr.control.Try;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.UUID;

/**
 * 共享授权缓存的编码、读写与版本失效机制，业务模块自行决定缓存键和内容。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public final class PermissionCacheTemplate {
    private static final Logger log = LoggerFactory.getLogger(PermissionCacheTemplate.class);
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Base64.Encoder KEY_ENCODER = Base64.getUrlEncoder().withoutPadding();
    private final CacheStringOperations storage;
    private final Duration ttl;

    public PermissionCacheTemplate(CacheStringOperations storage, Duration ttl) {
        this.storage = storage;
        this.ttl = ttl;
    }

    public static String segment(String value) {
        return KEY_ENCODER.encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    public long expiresAt() {
        return System.currentTimeMillis() + ttl.toMillis();
    }

    public void invalidateAfterCommit(String key) {
        TransactionHelper.afterCommit(() -> invalidate(key));
    }

    private void invalidate(String key) {
        Try.run(() -> storage.set(key + ":rev", UUID.randomUUID().toString(), ttl))
                .onFailure(error -> log.warn("权限缓存失效失败", error));
    }

    public String revision(String key) {
        final String revisionKey = key + ":rev";
        return Try.of(() -> Option.of(storage.get(revisionKey, String.class)).getOrElse(() -> {
            final String initial = UUID.randomUUID().toString();
            if (Boolean.TRUE.equals(storage.setIfAbsent(revisionKey, initial, ttl))) {
                return initial;
            }
            return Option.of(storage.get(revisionKey, String.class)).getOrElse(initial);
        })).getOrElse(() -> UUID.randomUUID().toString());
    }

    public <T> Option<T> read(String key, Class<T> type) {
        return Try.of(() -> Option.of(storage.get(key, String.class)).map(value -> JSON.readValue(value, type)))
                .getOrElse(Option.none());
    }

    public void write(String key, Object value) {
        Try.run(() -> storage.set(key, JSON.writeValueAsString(value), ttl))
                .onFailure(error -> log.debug("权限缓存写入失败", error));
    }
}
