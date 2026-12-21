package com.github.zeng.alt.storage.springcache;

import com.github.zeng.alt.lock.api.LockTemplate;
import com.github.zeng.alt.storage.CacheStringOperations;
import com.github.zeng.alt.storage.KeyPrefixStrategy;
import org.springframework.cache.Cache;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.util.PatternMatchUtils;

import java.time.Duration;
import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Spring Cache String 结构操作实现
 * 基于 Spring Cache 抽象实现基本键值操作
 *
 * @author zengJiaJun
 * @since 2026年06月04日
 * @version 1.0
 */
public class SpringCacheStringOperations implements CacheStringOperations {

    private final Cache cache;
    private final KeyPrefixStrategy keyPrefixStrategy;
    private final LockTemplate lockTemplate;

    public SpringCacheStringOperations(Cache cache, KeyPrefixStrategy keyPrefixStrategy, LockTemplate lockTemplate) {
        this.cache = cache;
        this.keyPrefixStrategy = keyPrefixStrategy;
        this.lockTemplate = lockTemplate;
    }

    private String wrap(String key) {
        return keyPrefixStrategy.map(key);
    }


    /**
     * @param value 缓存值
     * @param deadline 到期时刻，单位为 Unix 毫秒
     */
    record TimedValue(Object value, long deadline) {
        Duration remaining() {
            return Duration.ofMillis(Math.max(0, deadline - System.currentTimeMillis()));
        }
    }

    @Override
    public <T> void set(String key, T value) {
        cache.put(wrap(key), value);
    }

    @Override
    public <T> void set(String key, T value, Duration duration) {
        cache.put(wrap(key), timed(value, duration));
    }

    private TimedValue timed(Object value, Duration duration) {
        return new TimedValue(value, System.currentTimeMillis() + duration.toMillis());
    }

    private Cache.ValueWrapper current(String key) {
        final var entry = cache.get(key);
        if (entry != null && entry.get() instanceof TimedValue timed && timed.remaining().isZero()) {
            cache.evictIfPresent(key);
            return null;
        }
        return entry;
    }

    @Override
    public <T> T get(String key, Class<T> type) {
        final var entry = current(wrap(key));
        if (entry == null) {
            return null;
        }
        return type.cast(entry.get() instanceof TimedValue timed ? timed.value() : entry.get());
    }

    @Override
    public <T> Boolean setIfAbsent(String key, T value) {
        final String name = wrap(key);
        return current(name) == null && cache.putIfAbsent(name, value) == null;
    }

    @Override
    public <T> Boolean setIfAbsent(String key, T value, Duration duration) {
        return setIfAbsent(key, timed(value, duration));
    }

    @Override
    public Boolean expire(String key, Duration duration) {
        final var entry = current(wrap(key));
        if (entry == null) {
            return false;
        }
        set(key, entry.get() instanceof TimedValue timed ? timed.value() : entry.get(), duration);
        return true;
    }

    @Override
    public Long getExpire(String key) {
        final String name = wrap(key);
        final var entry = current(name);
        if (entry == null) {
            return -2L;
        }
        if (entry.get() instanceof TimedValue timed) {
            return timed.remaining().toSeconds();
        }
        if (cache instanceof CaffeineCache caffeine) {
            return caffeine.getNativeCache().policy().expireVariably()
                    .flatMap(expiry -> expiry.getExpiresAfter(name)).map(Duration::toSeconds).orElse(-1L);
        }
        return -1L;
    }

    @Override
    public Boolean delete(String key) {
        final String name = wrap(key);
        return current(name) != null && cache.evictIfPresent(name);
    }

    @Override
    public long delete(String... keys) {
        return keys == null ? 0 : Arrays.stream(keys).filter(this::delete).count();
    }

    @Override
    public boolean supportsPatternDeletion() {
        return cache instanceof CaffeineCache || cache.getNativeCache() instanceof Map<?, ?>;
    }

    @Override
    public long deleteByPattern(String pattern) {
        final Object store = cache instanceof CaffeineCache caffeine
                ? caffeine.getNativeCache().asMap() : cache.getNativeCache();
        if (!(store instanceof Map<?, ?> entries)) {
            throw new UnsupportedOperationException("此 Spring Cache 实现不支持枚举缓存键");
        }
        final String mapped = wrap(pattern);
        return entries.keySet().stream().filter(String.class::isInstance).map(String.class::cast)
                .filter(name -> PatternMatchUtils.simpleMatch(mapped, name))
                .filter(name -> current(name) != null && cache.evictIfPresent(name)).count();
    }

    @Override
    public Boolean hasKey(String key) {
        return current(wrap(key)) != null;
    }

    @Override
    public Long increment(String key) {
        return increment(key, 1L);
    }

    @Override
    public synchronized Long increment(String key, long delta) {
        final String name = wrap(key);
        return lockTemplate.execute("lock:" + name, 5, 10, TimeUnit.SECONDS, () -> {
            final var entry = current(name);
            final Object previous = entry == null ? 0L : entry.get();
            if (previous instanceof TimedValue timed) {
                final long next = ((Number) timed.value()).longValue() + delta;
                cache.put(name, new TimedValue(next, timed.deadline()));
                return next;
            }
            final long next = ((Number) previous).longValue() + delta;
            cache.put(name, next);
            return next;
        });
    }
}
