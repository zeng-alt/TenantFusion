package com.github.zeng.alt.admin.infrastructure.repository;

import com.github.zeng.alt.admin.domain.model.aggregate.DataPermissionRule;
import com.github.zeng.alt.admin.domain.model.value.DataPermissionRuleTarget;
import com.github.zeng.alt.admin.domain.port.repository.DataPermissionRuleRepository;
import com.github.zeng.alt.admin.infrastructure.entity.DataPermissionEntity;
import com.github.zeng.alt.admin.infrastructure.entity.DataPermissionResource;
import com.github.zeng.alt.admin.infrastructure.security.SecurityOperationCatalog;
import io.vavr.control.Option;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Repository;

import java.util.Set;

/**
 * 将 DATA 规则的写入仓储接到现有 JPA 表和权限定义锁。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Repository
@RequiredArgsConstructor
public class JpaDataPermissionRuleRepository implements DataPermissionRuleRepository {
    private final DataPermissionRepository rules;
    private final DepartmentRepository departments;
    private final SecurityOperationCatalog catalog;
    private final EntityManager entities;
    private final DataPermissionRuleEntityMapper mapper;

    @Override
    public Option<DataPermissionRule> findById(String tenant, Long id) {
        return rules.findBusinessRule(id, tenant).map(mapper::toRule);
    }

    @Override
    public Option<DataPermissionRuleTarget> lockTarget(String tenant, @Nullable String serviceId, String resource,
                                                       String roleCode) {
        return catalog.lockDataPermission(tenant, serviceId, resource).map(operation ->
                new DataPermissionRuleTarget(operation.getPermissionId(), operation.getServiceId(),
                        operation.getResourceCode(), roleCode));
    }

    @Override
    public boolean existsOtherRule(String tenant, DataPermissionRuleTarget target, Option<Long> editingId) {
        return rules.existsOtherRule(tenant, target.permissionId(), target.roleCode(), editingId.getOrNull());
    }

    @Override
    public boolean containsEnabledDepartments(String tenant, Set<Long> departmentIds) {
        return departments.countByTenantByAndDeptIdInAndEnabledTrue(tenant, departmentIds) == departmentIds.size();
    }

    @Override
    public DataPermissionRule save(DataPermissionRule rule) {
        final var entity = rule.id().map(id -> entities.getReference(DataPermissionEntity.class, id))
                .getOrElse(DataPermissionEntity::new);
        mapper.merge(rule, entity);
        entity.setPermission(entities.getReference(DataPermissionResource.class, rule.target().permissionId()));
        return mapper.toRule(rules.save(entity));
    }

    @Override
    public void delete(DataPermissionRule rule) {
        rules.deleteById(rule.id().get());
    }
}
