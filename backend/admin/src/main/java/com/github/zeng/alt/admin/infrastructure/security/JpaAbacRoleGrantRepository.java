package com.github.zeng.alt.admin.infrastructure.security;

import com.github.zeng.alt.admin.domain.model.AbacRole;
import com.github.zeng.alt.admin.domain.model.AbacRoleGrant;
import com.github.zeng.alt.admin.domain.port.AbacRoleGrantRepository;
import com.github.zeng.alt.admin.infrastructure.entity.BusinessPermission;
import com.github.zeng.alt.admin.infrastructure.entity.Role;
import com.github.zeng.alt.admin.infrastructure.repository.RolePermissionRepository;
import com.github.zeng.alt.admin.infrastructure.repository.RoleRepository;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Set;

/**
 * 将 ABAC 角色授权端口接入统一的角色权限关系。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Repository
@RequiredArgsConstructor
public class JpaAbacRoleGrantRepository implements AbacRoleGrantRepository {
    private final RolePermissionRepository grants;
    private final RoleRepository roles;
    private final EntityManager entities;
    private final BusinessPermissionGrantService businessGrants;

    @Override
    public List<AbacRoleGrant> listGrants(String tenant, Long permissionId) {
        return grants.listBusinessGrants(tenant, permissionId).stream()
                .map(grant -> new AbacRoleGrant(grant.getId(), grant.getRole().getRoleId(), grant.getRole().getCode(),
                        Boolean.TRUE.equals(grant.getRole().getEnabled())))
                .toList();
    }

    @Override
    public List<AbacRole> listEnabledRoles(String tenant, Set<String> roleCodes) {
        return roles.findByTenantByAndCodeInAndEnabledTrue(tenant, roleCodes).stream()
                .map(role -> new AbacRole(role.getRoleId(), role.getCode()))
                .toList();
    }

    @Override
    public void revoke(AbacRoleGrant grant) {
        grants.deleteById(grant.id());
    }

    @Override
    public void grant(String tenant, Long permissionId, AbacRole role) {
        businessGrants.grant(tenant, entities.getReference(Role.class, role.id()),
                entities.getReference(BusinessPermission.class, permissionId));
    }
}
