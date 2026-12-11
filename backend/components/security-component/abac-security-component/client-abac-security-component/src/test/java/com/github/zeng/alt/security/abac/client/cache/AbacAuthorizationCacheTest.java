package com.github.zeng.alt.security.abac.client.cache;

import com.github.zeng.alt.storage.GuavaCacheStringOperations;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证 ABAC 缓存隔离和事务提交后失效。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class AbacAuthorizationCacheTest {
    private static final Set<String> EDITOR = Set.of("EDITOR");
    private static final Set<String> UPDATE = Set.of("user:update");
    private final AbacAuthorizationCache cache = new AbacAuthorizationCache(
            new GuavaCacheStringOperations(), Duration.ofMinutes(5));

    @Test
    void scopesDefinitionsAndGrantsByTenantServiceAndRole() {
        final var admin = cache.service("master", "admin");
        assertThat(admin.enabled("user:update", () -> true)).isTrue();
        assertThat(admin.enabled("user:update", () -> false)).isTrue();
        assertThat(admin.operations(EDITOR, missing -> Map.of("EDITOR", UPDATE))).isEqualTo(UPDATE);

        assertThat(admin.operations(Set.of("EDITOR", "AUDITOR"), missing -> {
            assertThat(missing).containsExactly("AUDITOR");
            return Map.of();
        })).isEqualTo(UPDATE);
        assertThat(cache.service("master", "workflow").operations(EDITOR, missing -> Map.of())).isEmpty();
        assertThat(cache.service("other", "admin").operations(EDITOR, missing -> Map.of())).isEmpty();
        assertThat(cache.service("other", "admin").enabled("user:update", () -> false)).isFalse();
    }

    @Test
    void definitionChangesInvalidateGrantsAfterCommit() {
        final var before = cache.service("master", "admin");
        assertThat(before.enabled("user:update", () -> true)).isTrue();
        assertThat(before.operations(EDITOR, missing -> Map.of("EDITOR", UPDATE))).isEqualTo(UPDATE);

        TransactionSynchronizationManager.initSynchronization();
        try {
            cache.invalidateService("master", "admin");
            assertThat(cache.service("master", "admin").enabled("user:update", () -> false)).isTrue();
            TransactionSynchronizationManager.getSynchronizations().forEach(sync -> sync.afterCommit());
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }

        final var after = cache.service("master", "admin");
        assertThat(after.enabled("user:update", () -> false)).isFalse();
        assertThat(after.operations(EDITOR, missing -> Map.of())).isEmpty();
    }
}
