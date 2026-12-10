package com.github.zeng.alt.admin.infrastructure.security;

import com.github.zeng.alt.admin.infrastructure.entity.DataPermissionEntity;
import com.github.zeng.alt.admin.infrastructure.repository.PolicyRuleRepository;
import com.github.zeng.alt.admin.infrastructure.repository.RolePermissionRepository;
import com.github.zeng.alt.security.abac.core.AbacProperties;
import com.github.zeng.alt.security.data.DataPermissionPolicyLoader;
import com.github.zeng.alt.security.data.DataPermissionRule;
import com.github.zeng.alt.security.data.DataPermissionSubject;
import io.vavr.control.Either;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 按当前租户、查询权限和授权角色加载规则；未实现的资源 ABAC 查询约束明确拒绝。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Component
@RequiredArgsConstructor
public class JpaDataPermissionPolicyLoader implements DataPermissionPolicyLoader {
    private final EntityManager entityManager;
    private final PolicyRuleRepository abacPolicies;
    private final AbacProperties abacProperties;
    private final SecurityOperationCatalog catalog;
    private final RolePermissionRepository grants;

    @Override
    public Either<String, List<DataPermissionRule>> list(
            String resource,
            String permission,
            DataPermissionSubject subject
    ) {
        return listForService(catalog.serviceId(), resource, permission, subject);
    }

    public Either<String, List<DataPermissionRule>> listForService(
            String service, String resource, String permission, DataPermissionSubject subject
    ) {
        final var permissionDefinition = catalog.findPermission(SecurityOperationKind.DATA, service, permission)
                .filter(definition -> resource.equals(definition.getResourceCode()));
        if (permissionDefinition.isEmpty()) {
            return Either.left("未声明当前资源的数据权限");
        }
        if (catalog.findPermission(SecurityOperationKind.ABAC, service, permission)
                .exists(com.github.zeng.alt.admin.infrastructure.entity.BusinessPermission::isRequiresPolicy)
                || !abacPolicies.listByPermission(subject.tenant(), service, permission).isEmpty()
                || abacProperties.getRequiredPermissions().contains(permission)) {
            return Either.left("此查询的 ABAC 约束尚不支持下推，已拒绝查询");
        }
        if (subject.roles().isEmpty()) {
            return Either.right(List.of());
        }
        final Long permissionId = permissionDefinition.get().getPermissionId();
        final var roles = grants.listGrantedRoles(subject.tenant(), permissionId, subject.roles());
        if (roles.isEmpty()) {
            return Either.right(List.of());
        }
        return Either.right(entityManager.createQuery("""
                select distinct rule from DataPermissionEntity rule left join fetch rule.departmentIds
                where rule.tenantBy = :tenant and rule.permission.permissionId = :permissionId
                  and rule.roleCode in :roles and rule.enabled = true
                """, DataPermissionEntity.class)
                .setParameter("tenant", subject.tenant()).setParameter("permissionId", permissionId)
                .setParameter("roles", roles)
                .getResultList().stream().map(rule -> new DataPermissionRule(rule.getScope(), rule.getDepartmentIds()))
                .toList());
    }
}
