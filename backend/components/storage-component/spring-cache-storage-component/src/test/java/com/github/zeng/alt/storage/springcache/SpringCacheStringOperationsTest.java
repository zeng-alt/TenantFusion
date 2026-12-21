package com.github.zeng.alt.storage.springcache;

import com.github.zeng.alt.lock.api.NoOpLockTemplate;
import com.github.zeng.alt.storage.KeyPrefixStrategy;
import com.github.zeng.alt.storage.StorageProperties;
import org.junit.jupiter.api.Test;
import org.springframework.cache.concurrent.ConcurrentMapCache;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * SpringCacheStringOperations 行为回归测试。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class SpringCacheStringOperationsTest {
    private final SpringCacheStringOperations ops = new SpringCacheStringOperations(
            new ConcurrentMapCache("test"), KeyPrefixStrategy.of("app"), new NoOpLockTemplate()
    );

    @Test
    void expiresIndividualKeysAndAllowsReuse() throws InterruptedException {
        ops.set("a", "old", Duration.ofMillis(5));
        ops.set("b", "live");
        Thread.sleep(30);
        assertThat(ops.get("a", String.class)).isNull();
        assertThat(ops.hasKey("a")).isFalse();
        assertThat(ops.getExpire("a")).isEqualTo(-2);
        assertThat(ops.setIfAbsent("a", "new", Duration.ofMinutes(1))).isTrue();
        assertThat(ops.setIfAbsent("a", "wrong")).isFalse();
        assertThat(ops.expire("a", Duration.ofSeconds(20))).isTrue();
        assertThat(ops.getExpire("a")).isBetween(18L, 20L);
        assertThat(ops.get("b", String.class)).isEqualTo("live");
    }

    @Test
    void incrementsPerKeyAndRemovesOnlyMatchingKeys() {
        assertThat(ops.increment("u:a")).isOne();
        assertThat(ops.increment("u:b")).isOne();
        assertThat(ops.increment("u:b", 4)).isEqualTo(5);
        assertThat(ops.increment("v:c")).isOne();
        assertThat(ops.deleteByPattern("u:*")).isEqualTo(2);
        assertThat(ops.hasKey("v:c")).isTrue();
        assertThat(ops.delete("u:a")).isFalse();
    }

    @Test
    void configuredCaffeineUsesExplicitTtlInsteadOfTheDefault() throws InterruptedException {
        final var properties = new StorageProperties();
        properties.setExpireTime(Duration.ofMillis(5));
        final var cache = new SpringCacheStorageAutoConfiguration().storageCache(properties);
        final var strings = new SpringCacheStringOperations(cache, KeyPrefixStrategy.of("app"), new NoOpLockTemplate());
        strings.set("prefix:default", "short");
        strings.set("prefix:custom", "long", Duration.ofMinutes(2));
        Thread.sleep(30);
        assertThat(strings.hasKey("prefix:default")).isFalse();
        assertThat(strings.get("prefix:custom", String.class)).isEqualTo("long");
        assertThat(strings.deleteByPattern("prefix:*")).isEqualTo(1L);
    }
}
