package com.github.zeng.alt.security.data.cache;

import com.github.zeng.alt.security.cache.PermissionCacheTemplate;
import com.github.zeng.alt.security.data.model.DataPermissionRule;
import com.github.zeng.alt.storage.CacheStringOperations;
import io.vavr.control.Option;
import lombok.RequiredArgsConstructor;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;

import static com.github.zeng.alt.security.cache.PermissionCacheTemplate.segment;

/**
 * 按服务、权限和角色缓存原始数据范围规则，规则由调用方从权威来源批量加载。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public class DataPermissionCache {
    private final PermissionCacheTemplate cache;

    public DataPermissionCache(CacheStringOperations storage, Duration ttl) {
        cache = new PermissionCacheTemplate(storage, ttl);
    }

    /** 为同一次查询选定服务版本，供权限定义和角色规则共同使用。 */
    public ResourceScope resource(String tenant, String serviceId, String resource) {
        final String serviceKey = serviceKey(tenant, serviceId);
        final String resourceKey = serviceKey + ":resource:" + segment(resource);
        return new ResourceScope(tenantKey(tenant), resourceKey, cache.revision(serviceKey));
    }

    /** 精确失效指定资源的单个角色规则，事务成功后生效。 */
    public void invalidateRule(String tenant, String serviceId, String resource, String roleCode) {
        final String resourceKey = serviceKey(tenant, serviceId) + ":resource:" + segment(resource);
        cache.invalidateAfterCommit(ruleKey(resourceKey, roleCode));
    }

    /** 失效租户内该角色在各服务下的规则，事务成功后生效。 */
    public void invalidateRole(String tenant, String roleCode) {
        cache.invalidateAfterCommit(tenantKey(tenant) + ":role:" + segment(roleCode));
    }

    /** 失效服务的定义及角色规则，事务成功后生效。 */
    public void invalidateService(String tenant, String serviceId) {
        cache.invalidateAfterCommit(serviceKey(tenant, serviceId));
    }

    private static String serviceKey(String tenant, String serviceId) {
        return tenantKey(tenant) + ":service:" + segment(serviceId);
    }

    private static String tenantKey(String tenant) {
        return "data-permission:v1:" + segment(tenant);
    }

    private static String ruleKey(String resourceKey, String roleCode) {
        return resourceKey + ":role:" + segment(roleCode);
    }

    /**
     * 已启用的数据权限定义。
     *
     * @param id 权限主键
     * @param resourceCode 权限所保护的资源编码
     * @author zeng-alt
     * @since 0.0.1-SNAPSHOT
     */
    public record Definition(long id, String resourceCode) {
    }

    record StoredDefinition(Definition definition, long expiresAt) {
    }

    record StoredRules(List<DataPermissionRule> rules, long expiresAt) {
    }

    /**
     * 一次权限读取内固定的服务版本。
     *
     * @author zeng-alt
     * @since 0.0.1-SNAPSHOT
     */
    @RequiredArgsConstructor
    public final class ResourceScope {
        private final String tenantKey;
        private final String resourceKey;
        private final String serviceRevision;

        /** 读取或加载权限定义，缺失时交给调用方处理。 */
        public Option<Definition> definition(Supplier<Option<Definition>> load) {
            final String key = resourceKey + ":definition:" + serviceRevision;
            return cache.read(key, StoredDefinition.class)
                    .filter(stored -> stored.expiresAt() > System.currentTimeMillis())
                    .map(StoredDefinition::definition)
                    .orElse(() -> load.get().peek(definition -> cache.write(key,
                            new StoredDefinition(definition, cache.expiresAt()))));
        }

        /** 读取角色规则并合并缓存未命中的角色。加载结果中缺席的角色按无授权缓存。 */
        public List<DataPermissionRule> rules(Set<String> roles, Function<Set<String>, Map<String, List<DataPermissionRule>>> load) {
            final List<DataPermissionRule> rules = new ArrayList<>();
            final Map<String, String> missingKeyByRole = new LinkedHashMap<>();
            for (String role : roles) {
                final String roleKey = ruleKey(resourceKey, role);
                final String key = roleKey + ":rules:" + serviceRevision + ":"
                        + cache.revision(tenantKey + ":role:" + segment(role)) + ":" + cache.revision(roleKey);
                final var cached = cache.read(key, StoredRules.class)
                        .filter(stored -> stored.expiresAt() > System.currentTimeMillis());
                if (cached.isEmpty()) {
                    missingKeyByRole.put(role, key);
                    continue;
                }
                rules.addAll(cached.get().rules());
            }
            if (!missingKeyByRole.isEmpty()) {
                final var loaded = load.apply(Set.copyOf(missingKeyByRole.keySet()));
                missingKeyByRole.forEach((role, key) -> {
                    final List<DataPermissionRule> roleRules = loaded.getOrDefault(role, List.of());
                    rules.addAll(roleRules);
                    cache.write(key, new StoredRules(roleRules, cache.expiresAt()));
                });
            }
            return List.copyOf(rules);
        }
    }
}
