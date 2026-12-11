package com.github.zeng.alt.security.abac.client.cache;

import com.github.zeng.alt.storage.CacheStringOperations;
import io.vavr.control.Option;
import io.vavr.control.Try;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Function;

/**
 * 缓存服务的 ABAC 定义及角色拥有的方法编码。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Slf4j
@RequiredArgsConstructor
public class AbacAuthorizationCache {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Base64.Encoder KEY_ENCODER = Base64.getUrlEncoder().withoutPadding();

    private final CacheStringOperations storage;
    private final Duration ttl;

    /** 为同一次授权读取固定服务版本，供定义和角色授权共同使用。 */
    public ServiceScope service(String tenant, String serviceId) {
        final String key = serviceKey(tenant, serviceId);
        return new ServiceScope(tenantKey(tenant), key + ":" + revision(key));
    }

    /** 定义变化同时影响权限启用状态和各角色拥有的方法编码。 */
    public void invalidateService(String tenant, String serviceId) {
        invalidateAfterCommit(serviceKey(tenant, serviceId));
    }

    /** 在角色或授权关系变化提交后失效该角色的权限。 */
    public void invalidateRole(String tenant, String roleCode) {
        invalidateAfterCommit(roleKey(tenantKey(tenant), roleCode));
    }

    private void invalidateAfterCommit(String key) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            invalidate(key);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                invalidate(key);
            }
        });
    }

    private void invalidate(String key) {
        Try.run(() -> storage.set(key + ":rev", UUID.randomUUID().toString(), ttl))
                .onFailure(error -> log.warn("ABAC 权限缓存失效失败", error));
    }

    private String revision(String key) {
        final String revisionKey = key + ":rev";
        return Try.of(() -> Option.of(storage.get(revisionKey, String.class)).getOrElse(() -> {
            final String initial = UUID.randomUUID().toString();
            if (Boolean.TRUE.equals(storage.setIfAbsent(revisionKey, initial, ttl))) {
                return initial;
            }
            return Option.of(storage.get(revisionKey, String.class)).getOrElse(initial);
        })).getOrElse(() -> UUID.randomUUID().toString());
    }

    private <T> Option<T> read(String key, Class<T> type) {
        return Try.of(() -> Option.of(storage.get(key, String.class)).map(value -> JSON.readValue(value, type)))
                .getOrElse(Option.none());
    }

    private void write(String key, Object value) {
        Try.run(() -> storage.set(key, JSON.writeValueAsString(value), ttl))
                .onFailure(error -> log.debug("ABAC 权限缓存写入失败", error));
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

    private static String segment(String value) {
        return KEY_ENCODER.encodeToString(value.getBytes(StandardCharsets.UTF_8));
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
            return read(key, Definition.class).filter(saved -> saved.expiresAt() > System.currentTimeMillis())
                    .map(Definition::enabled).getOrElse(() -> {
                        final boolean enabled = load.getAsBoolean();
                        write(key, new Definition(enabled, System.currentTimeMillis() + ttl.toMillis()));
                        return enabled;
                    });
        }

        /** 合并角色的方法编码，只批量加载未命中的角色。 */
        public Set<String> operations(Set<String> roles, Function<Set<String>, Map<String, Set<String>>> load) {
            final Set<String> permissions = new HashSet<>();
            final Map<String, String> missingKeyByRole = new LinkedHashMap<>();
            for (String role : roles) {
                final String key = versionedServiceKey + ":role:" + segment(role) + ":"
                        + revision(roleKey(tenantKey, role));
                final var saved = read(key, RoleGrants.class).filter(entry -> entry.expiresAt() > System.currentTimeMillis());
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
                    write(key, new RoleGrants(grants, System.currentTimeMillis() + ttl.toMillis()));
                });
            }
            return Set.copyOf(permissions);
        }
    }
}
