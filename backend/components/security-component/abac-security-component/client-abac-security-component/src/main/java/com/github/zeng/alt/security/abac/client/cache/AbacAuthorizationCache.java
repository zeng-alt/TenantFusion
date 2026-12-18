package com.github.zeng.alt.security.abac.client.cache;

import com.github.zeng.alt.security.cache.PermissionCacheTemplate;
import com.github.zeng.alt.storage.CacheStringOperations;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

import java.time.Duration;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Function;

import static com.github.zeng.alt.security.cache.PermissionCacheTemplate.segment;

/**
 * 缓存服务的 ABAC 定义及角色拥有的方法编码。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public class AbacAuthorizationCache {
    private final PermissionCacheTemplate cache;

    public AbacAuthorizationCache(CacheStringOperations storage, Duration ttl) {
        cache = new PermissionCacheTemplate(storage, ttl);
    }

    /** 为同一次授权读取固定服务版本，供定义和角色授权共同使用。 */
    public ServiceScope service(String tenant, String serviceId) {
        final String key = serviceKey(tenant, serviceId);
        return new ServiceScope(tenantKey(tenant), key + ":" + cache.revision(key));
    }

    /** 定义变化同时影响权限启用状态和各角色拥有的方法编码。 */
    public void invalidateService(String tenant, String serviceId) {
        cache.invalidateAfterCommit(serviceKey(tenant, serviceId));
    }

    /** 在角色或授权关系变化提交后失效该角色的权限。 */
    public void invalidateRole(String tenant, String roleCode) {
        cache.invalidateAfterCommit(roleKey(tenantKey(tenant), roleCode));
    }

    private static String tenantKey(String tenant) {
        return "abac-authorization:v1:" + segment(tenant);
    }

    private static String serviceKey(String tenant, String serviceId) {
        return tenantKey(tenant) + ":service:" + segment(serviceId);
    }

    private static String roleKey(String tenantKey, String role) {
        return tenantKey + ":role:" + segment(role);
    }

    record Definition(boolean enabled, long expiresAt) {
    }

    record RoleGrants(Set<String> permissions, long expiresAt) {
    }

    /**
     * 一次请求内同一租户和服务的 ABAC 缓存视图。
     *
     * @author zeng-alt
     * @since 0.0.1-SNAPSHOT
     */
    @RequiredArgsConstructor(access = AccessLevel.PRIVATE)
    public final class ServiceScope {
        private final String tenantKey;
        private final String versionedServiceKey;

        /** 读取定义的启用状态，缺失时询问权威来源。 */
        public boolean enabled(String permission, BooleanSupplier load) {
            final String key = versionedServiceKey + ":definition:" + segment(permission);
            return cache.read(key, Definition.class).filter(saved -> saved.expiresAt() > System.currentTimeMillis())
                    .map(Definition::enabled).getOrElse(() -> {
                        final boolean enabled = load.getAsBoolean();
                        cache.write(key, new Definition(enabled, cache.expiresAt()));
                        return enabled;
                    });
        }

        /** 合并角色的方法编码，只批量加载未命中的角色。 */
        public Set<String> operations(Set<String> roles, Function<Set<String>, Map<String, Set<String>>> load) {
            final Set<String> permissions = new HashSet<>();
            final Map<String, String> missingKeyByRole = new LinkedHashMap<>();
            for (String role : roles) {
                final String key = versionedServiceKey + ":role:" + segment(role) + ":"
                        + cache.revision(roleKey(tenantKey, role));
                final var saved = cache.read(key, RoleGrants.class).filter(entry -> entry.expiresAt() > System.currentTimeMillis());
                if (saved.isEmpty()) {
                    missingKeyByRole.put(role, key);
                    continue;
                }
                permissions.addAll(saved.get().permissions());
            }
            if (!missingKeyByRole.isEmpty()) {
                final var loaded = load.apply(Set.copyOf(missingKeyByRole.keySet()));
                missingKeyByRole.forEach((role, key) -> {
                    final Set<String> grants = loaded.getOrDefault(role, Set.of());
                    permissions.addAll(grants);
                    cache.write(key, new RoleGrants(grants, cache.expiresAt()));
                });
            }
            return Set.copyOf(permissions);
        }
    }
}
