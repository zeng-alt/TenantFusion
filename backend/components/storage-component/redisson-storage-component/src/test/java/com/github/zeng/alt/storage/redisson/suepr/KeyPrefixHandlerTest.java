package com.github.zeng.alt.storage.redisson.suepr;

import com.github.zeng.alt.storage.KeyPrefixStrategy;
import org.junit.jupiter.api.Test;
import org.redisson.Redisson;
import org.redisson.api.RList;
import org.redisson.api.RMap;
import org.redisson.api.RedissonClient;
import org.redisson.config.Config;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;

import java.time.Duration;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * KeyPrefixHandler 行为回归测试。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class KeyPrefixHandlerTest {
    @Test
    void composesAndReversesPrefixes() {
        final var prefix = new KeyPrefixHandler("app:").andThen(KeyPrefixStrategy.identity())
                .andThen(KeyPrefixStrategy.of("tenant"));
        assertThat(prefix.map("k")).isEqualTo("tenant:app:k");
        assertThat(prefix.unmap("tenant:app:k")).isEqualTo("k");
    }

    @Test
    void preservesHashPositionsAndTrimsInPlace() {
        final var client = mock(RedissonClient.class);
        final RMap<String, Object> hash = mock(RMap.class);
        when(client.<String, Object>getMap("h")).thenReturn(hash);
        when(hash.getAll(Set.of("x", "y", "missing"))).thenReturn(Map.of("x", 1, "y", 2));
        assertThat(new RedissonHashOperations(client).multiGet("h", "y", "missing", "x", "y"))
                .containsExactly(2, null, 1, 2);
        final RList<String> entries = mock(RList.class);
        when(client.<String>getList("l")).thenReturn(entries);
        new RedissonListOperations(client).trim("l", 1, -1);
        verify(entries).trim(1, -1);
    }

    @Test
    void redisUsesComposedPrefixOnceAndDeletesOnlyMatchingKeys() {
        try (var redis = new GenericContainer<>(DockerImageName.parse("redis:7-alpine")).withExposedPorts(6379)) {
            redis.start();
            final var config = new Config();
            config.useSingleServer()
                    .setAddress("redis://" + redis.getHost() + ":" + redis.getMappedPort(6379))
                    .setNameMapper(new KeyPrefixHandler("app").andThen(KeyPrefixStrategy.of("tenant")));
            final var client = Redisson.create(config);
            try {
                final var strings = new RedissonStringOperations(client);
                final var template = new RedissonStorageTemplate(
                        client, KeyPrefixStrategy.of("tenant"), strings, null, null, null
                );
                strings.set("u:1", "one", Duration.ofSeconds(100));
                strings.set("v:1", "two");
                assertThat(template.hasKey("u:1")).isTrue();
                assertThat(template.getExpire("u:1")).isBetween(90L, 100L);
                assertThat(strings.deleteByPattern("u:*")).isOne();
                assertThat(template.hasKey("u:1")).isFalse();
                assertThat(template.hasKey("v:1")).isTrue();
            } finally {
                client.shutdown();
            }
        }
    }
}
