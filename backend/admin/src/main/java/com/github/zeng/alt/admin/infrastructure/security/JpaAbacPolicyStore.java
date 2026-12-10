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
                    final PolicyRule rule = mapper.toEntity(cmd);
                    rule.setTenantBy(cmd.tenant());
                    rule.setPermission(permission);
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
                        .map(permission -> {
                            mapper.merge(policy, rule);
                            rule.setPermission(permission);
                            return mapper.toPolicy(repository.save(rule));
                        }));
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
                    repository.delete(rule);
                    return true;
                });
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
