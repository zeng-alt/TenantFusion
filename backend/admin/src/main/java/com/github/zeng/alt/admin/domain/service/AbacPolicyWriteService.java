package com.github.zeng.alt.admin.domain.service;

import com.github.zeng.alt.admin.domain.model.aggregate.AbacPolicyRule;
import com.github.zeng.alt.admin.domain.model.value.AbacPolicyTarget;
import com.github.zeng.alt.admin.domain.port.repository.AbacPolicyRuleRepository;
import com.github.zeng.alt.security.abac.AbacFailure;
import com.github.zeng.alt.security.abac.AbacPolicy;
import com.github.zeng.alt.security.abac.server.AbacPolicyCreateCmd;
import com.github.zeng.alt.security.abac.server.spi.AbacPolicyStore;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import io.vavr.control.Either;
import io.vavr.control.Option;
import io.vavr.control.Try;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

/**
 * 通过领域仓储处理 ABAC 策略写入，接入公共组件的表达式校验与事务变更通知。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Service
@RequiredArgsConstructor
public class AbacPolicyWriteService implements AbacPolicyStore {
    private static final AbacFailure TENANT_MISMATCH = new AbacFailure("TENANT_MISMATCH", "策略租户与当前租户不一致");
    private static final AbacFailure POLICY_NOT_FOUND = new AbacFailure("POLICY_NOT_FOUND", "策略不存在");
    private static final AbacFailure PERMISSION_NOT_FOUND = new AbacFailure("PERMISSION_NOT_FOUND", "权限不存在");
    private final AbacPolicyRuleRepository rules;

    @Override
    public Option<AbacPolicy> findById(String tenant, String id) {
        return tenant.equals(TenantContextHolder.getTenantId()) ? findRule(tenant, id).map(this::toPolicy) : Option.none();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Either<AbacFailure, AbacPolicy> create(AbacPolicyCreateCmd command) {
        final String tenant = command.tenant();
        if (!tenant.equals(TenantContextHolder.getTenantId())) {
            return Either.left(TENANT_MISMATCH);
        }
        return rules.findTarget(command.permission(), command.preAuth()).toEither(PERMISSION_NOT_FOUND).map(target -> {
            rules.lock(tenant, Set.of(target.permissionId()));
            final var rule = AbacPolicyRule.create(tenant, target, command.condition(), rules.lastPosition(tenant, target));
            return toPolicy(rules.save(rule));
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Either<AbacFailure, AbacPolicy> update(AbacPolicy policy) {
        final String tenant = policy.tenant();
        if (!tenant.equals(TenantContextHolder.getTenantId())) {
            return Either.left(TENANT_MISMATCH);
        }
        return findRule(tenant, policy.id()).toEither(POLICY_NOT_FOUND)
                .flatMap(previous -> rules.findTarget(policy.permission(), policy.preAuth()).toEither(PERMISSION_NOT_FOUND)
                        .map(target -> update(previous, target, policy.condition())));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Either<AbacFailure, Boolean> delete(String tenant, String id) {
        if (!tenant.equals(TenantContextHolder.getTenantId())) {
            return Either.left(TENANT_MISMATCH);
        }
        return findRule(tenant, id).toEither(POLICY_NOT_FOUND).map(rule -> {
            rules.lock(tenant, Set.of(rule.target().permissionId()));
            rules.delete(rule);
            compact(tenant, rule.target());
            return true;
        });
    }

    private AbacPolicy update(AbacPolicyRule previous, AbacPolicyTarget target, String condition) {
        final String tenant = previous.tenant();
        rules.lock(tenant, Set.copyOf(List.of(previous.target().permissionId(), target.permissionId())));
        final boolean moved = !previous.target().equals(target);
        final var changed = moved ? previous.moveTo(target, condition, rules.lastPosition(tenant, target))
                : previous.changeCondition(condition);
        final var saved = rules.save(changed);
        if (moved) {
            compact(tenant, previous.target());
        }
        return toPolicy(saved);
    }

    private void compact(String tenant, AbacPolicyTarget target) {
        rules.savePositions(rules.listOrder(tenant, target.permissionId(), target.preAuth()).positions());
    }

    private Option<AbacPolicyRule> findRule(String tenant, String id) {
        return Try.of(() -> Long.parseLong(id)).toOption().flatMap(value -> rules.findById(tenant, value));
    }

    private AbacPolicy toPolicy(AbacPolicyRule rule) {
        return new AbacPolicy(rule.id().get().toString(), rule.tenant(), rule.target().permission(),
                rule.condition().getOrNull(), rule.target().preAuth());
    }
}
