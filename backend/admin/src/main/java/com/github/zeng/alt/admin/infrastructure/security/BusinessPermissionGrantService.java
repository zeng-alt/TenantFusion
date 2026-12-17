package com.github.zeng.alt.admin.infrastructure.security;

import com.github.zeng.alt.admin.domain.model.value.DataPermissionRuleTarget;
import com.github.zeng.alt.admin.domain.port.security.DataPermissionRuleGrantService;
import com.github.zeng.alt.admin.infrastructure.entity.AbacPermissionResource;
import com.github.zeng.alt.admin.infrastructure.entity.BusinessPermission;
import com.github.zeng.alt.admin.infrastructure.entity.DataPermissionResource;
import com.github.zeng.alt.admin.infrastructure.entity.Role;
import com.github.zeng.alt.admin.infrastructure.entity.RolePermission;
import com.github.zeng.alt.admin.infrastructure.repository.RolePermissionRepository;
import com.github.zeng.alt.admin.infrastructure.repository.RoleRepository;
import com.github.zeng.alt.security.abac.client.cache.AbacAuthorizationCache;
import io.vavr.control.Option;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.hibernate.Hibernate;
import org.springframework.modulith.NamedInterface;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 在规则维护事务中用统一角色权限关系授予业务权限。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Service
@NamedInterface("security")
@RequiredArgsConstructor
public class BusinessPermissionGrantService implements DataPermissionRuleGrantService {
    private final RolePermissionRepository grants;
    private final RoleRepository roles;
    private final AbacAuthorizationCache abacCache;
    private final EntityManager entities;

    @Override
    public Option<Long> findEnabledRoleId(String tenant, String roleCode) {
        return roles.findByTenantByAndCodeAndEnabledTrue(tenant, roleCode).map(Role::getRoleId);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void grant(String tenant, DataPermissionRuleTarget target, Long roleId) {
        grant(tenant, entities.getReference(Role.class, roleId),
                entities.getReference(DataPermissionResource.class, target.permissionId()));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void grant(String tenant, Role role, BusinessPermission permission) {
        final Long roleId = role.getRoleId();
        final Long permissionId = permission.getPermissionId();
        if (grants.existsByTenantByAndRoleRoleIdAndPermissionPermissionId(tenant, roleId, permissionId)) {
            return;
        }
        if (grants.reactivateBusinessGrant(tenant, roleId, permissionId) > 0) {
            // 原生更新恢复软删除的授权关系时不会触发 JPA 监听器。
            if (Hibernate.unproxy(permission) instanceof AbacPermissionResource) {
                abacCache.invalidateRole(tenant, role.getCode());
            }
            return;
        }
        final var grant = new RolePermission();
        grant.setTenantBy(tenant);
        grant.setRole(role);
        grant.setPermission(permission);
        grants.save(grant);
    }
}
