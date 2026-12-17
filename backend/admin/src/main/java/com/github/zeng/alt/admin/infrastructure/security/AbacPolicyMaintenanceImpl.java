package com.github.zeng.alt.admin.infrastructure.security;

import com.github.zeng.alt.admin.domain.port.security.AbacPolicyMaintenance;
import com.github.zeng.alt.admin.infrastructure.repository.PolicyRuleRepository;
import com.github.zeng.alt.security.abac.AbacFailure;
import com.github.zeng.alt.security.abac.client.cache.CachedAbacPolicyLoader;
import com.github.zeng.alt.security.abac.method.AbacExpressionValidator;
import com.github.zeng.alt.security.abac.method.AbacMethodResolver;
import com.github.zeng.alt.security.abac.policy.AbacPolicyQuery;
import com.github.zeng.alt.security.abac.spel.SpelAbacEvaluator;
import io.vavr.control.Either;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 通过运行时元数据、持久化和缓存提供策略维护能力。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Component
@RequiredArgsConstructor
public class AbacPolicyMaintenanceImpl implements AbacPolicyMaintenance {
    private final AbacMethodResolver methods;
    private final SpelAbacEvaluator evaluator;
    private final PolicyRuleRepository policies;
    private final CachedAbacPolicyLoader policyCache;

    @Override
    public Either<AbacFailure, Boolean> validate(String permission, String condition, boolean preAuth) {
        return new AbacExpressionValidator(evaluator).validate(condition, methods.getSchema(permission), preAuth);
    }

    @Override
    public boolean exists(String tenant, Long permissionId, Long policyId) {
        return policies.findWorkbenchPolicy(tenant, permissionId, policyId).isDefined();
    }

    @Override
    public Either<AbacFailure, Boolean> refresh(String tenant, String permission) {
        return policyCache.refresh(List.of(new AbacPolicyQuery(tenant, permission)));
    }
}
