package com.github.zeng.alt.security.data.cache;

import com.github.zeng.alt.security.data.model.DataPermissionRule;
import com.github.zeng.alt.storage.StorageAutoConfiguration;
import io.vavr.control.Option;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 数据权限缓存的作用域和失效测试。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class DataPermissionCacheTest {
    private static final Set<String> ROLES = Set.of("USER");
    private static final List<DataPermissionRule> SELF = List.of(new DataPermissionRule("SELF", Set.of()));
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(StorageAutoConfiguration.class, DataPermissionCacheAutoConfiguration.class));

    @Test
    void cachesEmptyRulesAndKeepsTenantsServicesAndRolesSeparate() {
        runner.run(context -> {
            final var cache = context.getBean(DataPermissionCache.class);
            final var definition = new DataPermissionCache.Definition(17L, "user");
            final var admin = cache.permission("master", "admin", "user:list");
            assertThat(admin.definition(() -> Option.of(definition)).get()).isEqualTo(definition);
            assertThat(admin.definition(Option::none).get()).isEqualTo(definition);
            assertThat(cache.permission("master", "workflow", "user:list").definition(Option::none)).isEmpty();
            assertThat(admin.rules(ROLES, roles -> Map.of())).isEmpty();
            assertThat(admin.rules(ROLES, roles -> Map.of("USER", SELF))).isEmpty();
            assertThat(admin.rules(Set.of("EDITOR"), roles -> Map.of("EDITOR", SELF))).isEqualTo(SELF);
            assertThat(cache.permission("master", "workflow", "user:list")
                    .rules(ROLES, roles -> Map.of("USER", SELF))).isEqualTo(SELF);
            assertThat(cache.permission("tenant", "admin", "user:list")
                    .rules(ROLES, roles -> Map.of("USER", SELF))).isEqualTo(SELF);
        });
    }

    @Test
    void invalidatingARuleDoesNotRepublishAnOlderConcurrentLoad() {
        runner.run(context -> {
            final var cache = context.getBean(DataPermissionCache.class);
            final var loads = new AtomicInteger();
            final var first = cache.permission("master", "admin", "user:list");
            assertThat(first.rules(ROLES, roles -> {
                cache.invalidateRule("master", "admin", "user:list", "USER");
                return Map.of("USER", SELF);
            })).isEqualTo(SELF);

            final var current = cache.permission("master", "admin", "user:list");
            assertThat(current.rules(ROLES, roles -> {
                loads.incrementAndGet();
                return Map.of();
            })).isEmpty();
            assertThat(current.rules(ROLES, roles -> {
                loads.incrementAndGet();
                return Map.of("USER", SELF);
            })).isEmpty();
            assertThat(loads).hasValue(1);
        });
    }
}
