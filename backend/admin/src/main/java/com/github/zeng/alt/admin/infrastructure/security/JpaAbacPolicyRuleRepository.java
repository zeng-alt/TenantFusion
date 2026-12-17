package com.github.zeng.alt.admin.infrastructure.security;

import com.github.zeng.alt.admin.domain.model.value.AbacPolicyOrder;
import com.github.zeng.alt.admin.domain.model.aggregate.AbacPolicyRule;
import com.github.zeng.alt.admin.domain.model.value.AbacPolicyTarget;
import com.github.zeng.alt.admin.domain.port.repository.AbacPolicyRuleRepository;
import com.github.zeng.alt.admin.infrastructure.entity.AbacPermissionResource;
import com.github.zeng.alt.admin.infrastructure.entity.PolicyRule;
import com.github.zeng.alt.admin.infrastructure.repository.PolicyRuleRepository;
import io.vavr.control.Option;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.Map;
import java.util.Set;

/**
 * 通过 JPA 实现 ABAC 领域策略的持久化与加锁。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Repository
@RequiredArgsConstructor
public class JpaAbacPolicyRuleRepository implements AbacPolicyRuleRepository {
    private final PolicyRuleRepository rules;
    private final SecurityOperationCatalog catalog;
    private final AbacPolicyMapper mapper;
    private final EntityManager entities;

    @Override
    public Option<AbacPolicyRule> findById(String tenant, Long id) {
        return rules.findBusinessRule(id, tenant, catalog.serviceId()).map(mapper::toRule);
    }

    @Override
    public Option<AbacPolicyTarget> findTarget(String permission, boolean preAuth) {
        return catalog.findPermission(SecurityOperationKind.ABAC, permission).map(definition ->
                new AbacPolicyTarget(definition.getPermissionId(), definition.getCode(), preAuth));
    }

    @Override
    public void lock(String tenant, Set<Long> permissionIds) {
        rules.lockOrdering(tenant, permissionIds);
    }

    @Override
    public int lastPosition(String tenant, AbacPolicyTarget target) {
        return rules.lastExecutionOrder(tenant, target.permissionId(), target.preAuth());
    }

    @Override
    public AbacPolicyOrder listOrder(String tenant, Long permissionId, boolean preAuth) {
        return new AbacPolicyOrder(rules.listForOrdering(tenant, permissionId, preAuth).stream()
                .map(PolicyRule::getPolicyRuleId).toList());
    }

    @Override
    public void savePositions(Map<Long, Integer> positions) {
        positions.forEach((id, position) -> entities.getReference(PolicyRule.class, id).setExecutionOrder(position));
    }

    @Override
    public AbacPolicyRule save(AbacPolicyRule rule) {
        final var entity = rule.id().map(id -> entities.getReference(PolicyRule.class, id)).getOrElse(PolicyRule::new);
        mapper.merge(rule, entity);
        entity.setPermission(entities.getReference(AbacPermissionResource.class, rule.target().permissionId()));
        return mapper.toRule(rules.save(entity));
    }

    @Override
    public void delete(AbacPolicyRule rule) {
        rules.delete(entities.getReference(PolicyRule.class, rule.id().get()));
    }
}
