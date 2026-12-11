package com.github.zeng.alt.admin.infrastructure.security;

import com.github.zeng.alt.admin.domain.port.AbacPolicyOrderRepository;
import com.github.zeng.alt.admin.infrastructure.entity.PolicyRule;
import com.github.zeng.alt.admin.infrastructure.repository.PolicyRuleRepository;
import com.github.zeng.alt.security.abac.AbacFailure;
import io.vavr.control.Either;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

/**
 * 按租户、方法权限及阶段维护连续的策略执行位置。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Repository
@RequiredArgsConstructor
public class JpaAbacPolicyOrderRepository implements AbacPolicyOrderRepository {
    private final PolicyRuleRepository policies;

    @Override
    public Either<AbacFailure, Boolean> move(String tenant, Long permissionId, boolean preAuth, Long policyId, int position) {
        lock(tenant, Set.of(permissionId));
        final List<PolicyRule> rules = policies.listForOrdering(tenant, permissionId, preAuth);
        final int oldIndex = IntStream.range(0, rules.size())
                .filter(index -> policyId.equals(rules.get(index).getPolicyRuleId())).findFirst().orElse(-1);
        if (oldIndex < 0) {
            return Either.left(new AbacFailure("POLICY_NOT_FOUND", "当前方法权限和授权阶段下不存在该策略"));
        }
        if (position > rules.size()) {
            return Either.left(new AbacFailure("INVALID_POLICY_POSITION", "目标位置超出当前阶段的策略数量"));
        }
        if (oldIndex == position - 1) {
            return Either.right(false);
        }
        final List<PolicyRule> reordered = new ArrayList<>(rules);
        reordered.add(position - 1, reordered.remove(oldIndex));
        assignPositions(reordered);
        return Either.right(true);
    }

    void lock(String tenant, Set<Long> permissionIds) {
        policies.lockOrdering(tenant, permissionIds);
    }

    int nextPosition(String tenant, Long permissionId, boolean preAuth) {
        return policies.nextExecutionOrder(tenant, permissionId, preAuth);
    }

    void compact(String tenant, Long permissionId, boolean preAuth) {
        assignPositions(policies.listForOrdering(tenant, permissionId, preAuth));
    }

    private void assignPositions(List<PolicyRule> rules) {
        IntStream.range(0, rules.size()).forEach(index -> rules.get(index).setExecutionOrder(index + 1));
    }
}
