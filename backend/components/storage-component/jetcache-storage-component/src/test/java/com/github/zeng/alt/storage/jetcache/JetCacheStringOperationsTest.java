package com.github.zeng.alt.storage.jetcache;

import com.alicp.jetcache.Cache;
import com.github.zeng.alt.lock.api.NoOpLockTemplate;
import com.github.zeng.alt.storage.KeyPrefixStrategy;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * JetCacheStringOperations 行为回归测试。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class JetCacheStringOperationsTest {
    @Test
    void consistentlyUsesMillisecondsAndPrefixes() {
        final Cache<String, Object> cache = mock(Cache.class, RETURNS_DEEP_STUBS);
        final var ops = new JetCacheStringOperations(cache, KeyPrefixStrategy.of("app"), new NoOpLockTemplate());
        assertThat(ops.supportsPatternDeletion()).isFalse();
        final var ttl = Duration.ofSeconds(1);
        ops.set("k", 1L, ttl);
        verify(cache).put("app:k", 1L, 1000L, TimeUnit.MILLISECONDS);
        ops.setIfAbsent("k", 1L, ttl);
        verify(cache).PUT_IF_ABSENT("app:k", 1L, 1000L, TimeUnit.MILLISECONDS);
        when(cache.get("app:k")).thenReturn(1L);
        ops.expire("k", ttl);
        verify(cache, times(2)).put("app:k", 1L, 1000L, TimeUnit.MILLISECONDS);
        ops.hasKey("k");
        verify(cache).GET("app:k");
        assertThat(ops.increment("new")).isOne();
    }
}
