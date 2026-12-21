package com.github.zeng.alt.storage;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * GuavaCacheStringOperations 行为回归测试。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class GuavaCacheStringOperationsTest {
    private final GuavaCacheStringOperations ops = new GuavaCacheStringOperations();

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
    void explicitSessionExpiryCanExceedTheDefaultDay() {
        ops.set("session", "value", Duration.ofDays(7));
        assertThat(ops.getExpire("session")).isGreaterThan(Duration.ofDays(6).toSeconds());
    }
}
