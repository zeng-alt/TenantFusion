package com.github.zeng.alt.security.data.cache;

import com.github.zeng.alt.security.data.model.DataPermissionRule;
import com.github.zeng.alt.storage.CacheStringOperations;
import io.vavr.control.Option;
import io.vavr.control.Try;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * 按服务、权限和角色缓存原始数据范围规则，规则由调用方从权威来源批量加载。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Slf4j
@RequiredArgsConstructor
public class DataPermissionCache {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Base64.Encoder KEY_ENCODER = Base64.getUrlEncoder().withoutPadding();

    private final CacheStringOperations storage;
    private final Duration ttl;

    /** 为同一次查询选定服务版本，供权限定义和角色规则共同使用。 */
    public PermissionScope permission(String tenant, String serviceId, String permission) {
        final String serviceKey = serviceKey(tenant, serviceId);
        final String permissionKey = serviceKey + ":permission:" + segment(permission);
        return new PermissionScope(tenantKey(tenant), permissionKey, revision(serviceKey));
    }

    /** 精确失效指定权限的单个角色规则，事务成功后生效。 */
    public void invalidateRule(String tenant, String serviceId, String permission, String roleCode) {
        final String permissionKey = serviceKey(tenant, serviceId) + ":permission:" + segment(permission);
        invalidateAfterCommit(ruleKey(permissionKey, roleCode));
    }

    /** 失效租户内该角色在各服务下的规则，事务成功后生效。 */
    public void invalidateRole(String tenant, String roleCode) {
        invalidateAfterCommit(tenantKey(tenant) + ":role:" + segment(roleCode));
    }

    /** 失效服务的定义及角色规则，事务成功后生效。 */
    public void invalidateService(String tenant, String serviceId) {
        invalidateAfterCommit(serviceKey(tenant, serviceId));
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
                .onFailure(error -> log.warn("DATA 权限缓存失效失败", error));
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
                .onFailure(error -> log.debug("DATA 权限缓存写入失败", error));
    }

    private static String serviceKey(String tenant, String serviceId) {
        return tenantKey(tenant) + ":service:" + segment(serviceId);
    }

    private static String tenantKey(String tenant) {
        return "data-permission:v1:" + segment(tenant);
    }

    private static String ruleKey(String permissionKey, String roleCode) {
        return permissionKey + ":role:" + segment(roleCode);
    }

    private static String segment(String value) {
        return KEY_ENCODER.encodeToString(value.getBytes(StandardCharsets.UTF_8));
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
    public final class PermissionScope {
        private final String tenantKey;
        private final String permissionKey;
        private final String serviceRevision;

        /** 读取或加载权限定义，缺失时交给调用方处理。 */
        public Option<Definition> definition(Supplier<Option<Definition>> load) {
            final String key = permissionKey + ":definition:" + serviceRevision;
            return read(key, StoredDefinition.class)
                    .filter(stored -> stored.expiresAt() > System.currentTimeMillis())
                    .map(StoredDefinition::definition)
                    .orElse(() -> load.get().peek(definition -> write(key,
                            new StoredDefinition(definition, System.currentTimeMillis() + ttl.toMillis()))));
        }

        /** 读取角色规则并合并缓存未命中的角色。加载结果中缺席的角色按无授权缓存。 */
        public List<DataPermissionRule> rules(Set<String> roles, Function<Set<String>, Map<String, List<DataPermissionRule>>> load) {
            final List<DataPermissionRule> rules = new ArrayList<>();
            final Map<String, String> missingKeyByRole = new LinkedHashMap<>();
            for (String role : roles) {
                final String roleKey = ruleKey(permissionKey, role);
                final String key = roleKey + ":rules:" + serviceRevision + ":"
                        + revision(tenantKey + ":role:" + segment(role)) + ":" + revision(roleKey);
                final var cached = read(key, StoredRules.class)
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
                    write(key, new StoredRules(roleRules, System.currentTimeMillis() + ttl.toMillis()));
                });
            }
            return List.copyOf(rules);
        }
    }
}
