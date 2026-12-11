package com.github.zeng.alt.admin.infrastructure.security;

import com.github.zeng.alt.admin.infrastructure.entity.DataPermissionEntity;
import com.github.zeng.alt.admin.infrastructure.repository.RolePermissionRepository;
import com.github.zeng.alt.security.data.cache.DataPermissionCache;
import com.github.zeng.alt.security.data.model.DataPermissionRule;
import com.github.zeng.alt.security.data.model.DataPermissionSubject;
import com.github.zeng.alt.security.data.spi.DataPermissionPolicyLoader;
import io.vavr.control.Either;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 按租户、服务、资源和授权角色加载数据范围规则。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Component
@RequiredArgsConstructor
public class JpaDataPermissionPolicyLoader implements DataPermissionPolicyLoader {
    private final EntityManager entityManager;
    private final SecurityOperationCatalog catalog;
    private final RolePermissionRepository grants;
    private final DataPermissionCache cache;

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
        final var cached = cache.permission(subject.tenant(), service, permission);
        return cached.definition(() -> catalog.findPermission(SecurityOperationKind.DATA, service, permission)
                        .map(definition -> new DataPermissionCache.Definition(
                                definition.getPermissionId(), definition.getResourceCode())))
                .filter(definition -> resource.equals(definition.resourceCode()))
                .toEither("未声明当前资源的数据权限")
                .map(definition -> cached.rules(subject.roles(),
                        missing -> loadRules(subject.tenant(), definition.id(), missing)));
    }

    private Map<String, List<DataPermissionRule>> loadRules(String tenant, long permissionId, Set<String> requestedRoles) {
        final var roles = grants.listGrantedRoles(tenant, permissionId, requestedRoles);
        if (roles.isEmpty()) {
            return Map.of();
        }
        return entityManager.createQuery("""
                select distinct rule from DataPermissionEntity rule left join fetch rule.departmentIds
                where rule.tenantBy = :tenant and rule.permission.permissionId = :permissionId
                  and rule.roleCode in :roles and rule.enabled = true
                """, DataPermissionEntity.class)
                .setParameter("tenant", tenant).setParameter("permissionId", permissionId)
                .setParameter("roles", roles)
                .getResultList().stream().collect(Collectors.groupingBy(DataPermissionEntity::getRoleCode,
                        Collectors.mapping(rule -> new DataPermissionRule(rule.getScope(), rule.getDepartmentIds()),
                                Collectors.toList())));
    }
}
