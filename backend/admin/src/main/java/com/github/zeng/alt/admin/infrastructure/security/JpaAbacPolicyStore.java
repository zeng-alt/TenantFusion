package com.github.zeng.alt.admin.infrastructure.security;

import com.github.zeng.alt.admin.infrastructure.entity.AbacPermissionResource;
import com.github.zeng.alt.admin.infrastructure.entity.PolicyRule;
import com.github.zeng.alt.admin.infrastructure.repository.PolicyRuleRepository;
import com.github.zeng.alt.security.abac.AbacFailure;
import com.github.zeng.alt.security.abac.AbacPolicy;
import com.github.zeng.alt.security.abac.server.AbacPolicyCreateCmd;
import com.github.zeng.alt.security.abac.server.spi.AbacPolicyStore;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import io.vavr.control.Either;
import io.vavr.control.Option;
import io.vavr.control.Try;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

/**
 * 在当前租户内按已声明的业务权限保存 ABAC 策略。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Component
@RequiredArgsConstructor
public class JpaAbacPolicyStore implements AbacPolicyStore {

    private final PolicyRuleRepository repository;
    private final SecurityOperationCatalog catalog;
    private final AbacPolicyMapper mapper;
    private final JpaAbacPolicyOrderRepository orders;

    @Override
    public Option<AbacPolicy> findById(String tenant, String id) {
        if (!tenant.equals(TenantContextHolder.getTenantId())) {
            return Option.none();
        }
        return findRule(tenant, id).map(mapper::toPolicy);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Either<AbacFailure, AbacPolicy> create(AbacPolicyCreateCmd cmd) {
        if (!cmd.tenant().equals(TenantContextHolder.getTenantId())) {
            return Either.left(new AbacFailure("TENANT_MISMATCH", "策略租户与当前租户不一致"));
        }
        return findPermission(cmd.permission())
                .map(permission -> {
                    final Long permissionId = permission.getPermissionId();
                    orders.lock(cmd.tenant(), Set.of(permissionId));
                    final PolicyRule rule = mapper.toEntity(cmd);
                    rule.setTenantBy(cmd.tenant());
                    rule.setPermission(permission);
                    rule.setExecutionOrder(orders.nextPosition(cmd.tenant(), permissionId, cmd.preAuth()));
                    return mapper.toPolicy(repository.save(rule));
                });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Either<AbacFailure, AbacPolicy> update(AbacPolicy policy) {
        if (!policy.tenant().equals(TenantContextHolder.getTenantId())) {
            return Either.left(new AbacFailure("TENANT_MISMATCH", "策略租户与当前租户不一致"));
        }
        return findRule(policy.tenant(), policy.id())
                .toEither(() -> new AbacFailure("POLICY_NOT_FOUND", "策略不存在"))
                .flatMap(rule -> findPermission(policy.permission())
                        .map(permission -> updateRule(policy, rule, permission)));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Either<AbacFailure, Boolean> delete(String tenant, String id) {
        if (!tenant.equals(TenantContextHolder.getTenantId())) {
            return Either.left(new AbacFailure("TENANT_MISMATCH", "策略租户与当前租户不一致"));
        }
        return findRule(tenant, id)
                .toEither(() -> new AbacFailure("POLICY_NOT_FOUND", "策略不存在"))
                .map(rule -> {
                    final Long permissionId = rule.getPermission().getPermissionId();
                    orders.lock(tenant, Set.of(permissionId));
                    repository.delete(rule);
                    orders.compact(tenant, permissionId, Boolean.TRUE.equals(rule.getPreAuth()));
                    return true;
                });
    }

    private AbacPolicy updateRule(AbacPolicy policy, PolicyRule rule, AbacPermissionResource permission) {
        final Long previousPermissionId = rule.getPermission().getPermissionId();
        final Long permissionId = permission.getPermissionId();
        final boolean previousPhase = Boolean.TRUE.equals(rule.getPreAuth());
        final boolean samePermission = previousPermissionId.equals(permissionId);
        final boolean moved = !samePermission || previousPhase != policy.preAuth();
        orders.lock(policy.tenant(), samePermission ? Set.of(permissionId) : Set.of(previousPermissionId, permissionId));
        if (moved) {
            rule.setExecutionOrder(orders.nextPosition(policy.tenant(), permissionId, policy.preAuth()));
        }
        mapper.merge(policy, rule);
        rule.setPermission(permission);
        final PolicyRule saved = repository.save(rule);
        if (moved) {
            orders.compact(policy.tenant(), previousPermissionId, previousPhase);
        }
        return mapper.toPolicy(saved);
    }

    private Either<AbacFailure, AbacPermissionResource> findPermission(String code) {
        return catalog.findPermission(SecurityOperationKind.ABAC, code).map(AbacPermissionResource.class::cast)
                .toEither(() -> new AbacFailure("PERMISSION_NOT_FOUND", "权限不存在"));
    }

    /**
     * 非数字 id 在当前存储中不可能存在；跨租户 id 由 {@code @TenantId} 过滤为空。
     */
    private Option<PolicyRule> findRule(String tenant, String id) {
        return Try.of(() -> Long.parseLong(id)).toOption()
                .flatMap(value -> repository.findBusinessRule(value, tenant, catalog.serviceId()));
    }

}
