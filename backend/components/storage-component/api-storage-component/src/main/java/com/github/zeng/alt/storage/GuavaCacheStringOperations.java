package com.github.zeng.alt.storage;

import com.google.common.cache.CacheBuilder;
import org.springframework.util.PatternMatchUtils;

import java.time.Duration;
import java.util.Arrays;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.TimeUnit;

/** 本地字符串存储，条目到期后按缺失处理。 */
public class GuavaCacheStringOperations implements CacheStringOperations {

    private static final Duration DEFAULT_TTL = Duration.ofDays(1);
    private final ConcurrentMap<String, Entry> entries = CacheBuilder.newBuilder().<String, Entry>build().asMap();
    private volatile long nextCleanup;

    /**
     * @param value 缓存值
     * @param deadline 到期时刻，单位为 Unix 毫秒
     */
    private record Entry(Object value, long deadline) {
        boolean expired() {
            return System.currentTimeMillis() >= deadline;
        }
    }

    @Override
    public <T> void set(String key, T value) {
        set(key, value, DEFAULT_TTL);
    }

    @Override
    public <T> void set(String key, T value, Duration duration) {
        entries.put(key, new Entry(value, deadline(duration)));
    }

    private long deadline(Duration duration) {
        // Guava 的全局写入过期时间会截短长租期，例如 7 天的登录会话。
        // 每次读取都检查到期时间，写入时顺带回收不再读取的过期条目。
        final long now = System.currentTimeMillis();
        if (now >= nextCleanup) {
            nextCleanup = now + TimeUnit.MINUTES.toMillis(1);
            entries.entrySet().removeIf(entry -> entry.getValue().deadline() <= now);
        }
        return now + duration.toMillis();
    }

    private Entry current(String key) {
        final Entry entry = entries.get(key);
        if (entry != null && entry.expired()) {
            entries.remove(key, entry);
            return null;
        }
        return entry;
    }

    @Override
    public <T> T get(String key, Class<T> clazz) {
        final Entry entry = current(key);
        return entry == null ? null : clazz.cast(entry.value());
    }

    @Override
    public <T> Boolean setIfAbsent(String key, T value) {
        return setIfAbsent(key, value, DEFAULT_TTL);
    }

    @Override
    public <T> Boolean setIfAbsent(String key, T value, Duration duration) {
        final var candidate = new Entry(value, deadline(duration));
        return entries.compute(key, (k, old) -> old == null || old.expired() ? candidate : old) == candidate;
    }

    @Override
    public Boolean expire(String key, Duration duration) {
        final long expiresAt = deadline(duration);
        return entries.computeIfPresent(key, (k, old) ->
                old.expired() ? null : new Entry(old.value(), expiresAt)) != null;
    }

    @Override
    public Long getExpire(String key) {
        final Entry entry = current(key);
        return entry == null ? -2L : Math.max(0L, entry.deadline() - System.currentTimeMillis()) / 1000;
    }

    @Override
    public Boolean delete(String key) {
        final Entry entry = entries.remove(key);
        return entry != null && !entry.expired();
    }

    @Override
    public long delete(String... keys) {
        return keys == null ? 0 : Arrays.stream(keys).filter(this::delete).count();
    }

    @Override
    public long deleteByPattern(String pattern) {
        return entries.keySet().stream().filter(key -> PatternMatchUtils.simpleMatch(pattern, key))
                .filter(this::delete).count();
    }

    @Override
    public Boolean hasKey(String key) {
        return current(key) != null;
    }

    @Override
    public Long increment(String key) {
        return increment(key, 1);
    }

    @Override
    public Long increment(String key, long delta) {
        final long expiresAt = deadline(DEFAULT_TTL);
        return (Long) entries.compute(key, (k, old) -> old == null || old.expired()
                ? new Entry(delta, expiresAt)
                : new Entry(((Number) old.value()).longValue() + delta, old.deadline())).value();
    }
}
