package com.github.zeng.alt.admin.infrastructure.security;

import com.github.zeng.alt.admin.domain.model.value.DataPermissionRuleTarget;
import com.github.zeng.alt.admin.domain.port.security.DataPermissionRuleGrantService;
import com.github.zeng.alt.admin.infrastructure.entity.DataPermissionResource;
import com.github.zeng.alt.admin.infrastructure.entity.Permission;
import com.github.zeng.alt.admin.infrastructure.entity.Role;
import com.github.zeng.alt.admin.infrastructure.entity.RolePermission;
import com.github.zeng.alt.admin.infrastructure.repository.PermissionRepository;
import com.github.zeng.alt.admin.infrastructure.repository.RolePermissionRepository;
import com.github.zeng.alt.admin.infrastructure.repository.RoleRepository;
import com.github.zeng.alt.api.exception.BaseException;
import com.github.zeng.alt.security.cache.TransactionHelper;
import com.github.zeng.alt.security.rbac.serve.repository.RbacResourceService;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import io.vavr.control.Option;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.NamedInterface;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 管理角色的菜单、接口和数据权限授权。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Service
@NamedInterface("security")
@RequiredArgsConstructor
public class RolePermissionGrantService implements DataPermissionRuleGrantService {
    private final RolePermissionRepository grants;
    private final RoleRepository roles;
    private final EntityManager entities;
    private final PermissionRepository resources;
    private final RbacResourceService rbac;

    @Override
    public Option<Long> findEnabledRoleId(String tenant, String roleCode) {
        return roles.findByTenantByAndCodeAndEnabledTrue(tenant, roleCode).map(Role::getRoleId);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void grant(String tenant, DataPermissionRuleTarget target, Long roleId) {
        if (grants.existsByTenantByAndRoleRoleIdAndPermissionPermissionId(tenant, roleId, target.permissionId())) {
            return;
        }
        grants.save(new RolePermission(tenant, entities.getReference(Role.class, roleId),
                entities.getReference(DataPermissionResource.class, target.permissionId())));
    }

    /** 替换或追加菜单和接口权限，不改动 ABAC 和 DATA 的授权。 */
    @Transactional(propagation = Propagation.MANDATORY)
    public void saveResources(Long roleId, String roleCode, Set<Long> permissionIds, boolean replace) {
        final var existing = grants.findByRoleId(roleId).stream()
                .filter(grant -> isResource(grant.getPermission())).toList();
        final var assigned = existing.stream().map(grant -> grant.getPermission().getPermissionId())
                .collect(Collectors.toSet());
        final var missing = permissionIds.stream().filter(id -> !assigned.contains(id)).toList();
        final var additions = resources.findByIdIn(missing);
        if (additions.size() != missing.size() || additions.stream().anyMatch(permission -> !isResource(permission))) {
            throw new BaseException("请选择当前租户的菜单或接口权限");
        }
        if (replace) {
            grants.deleteAll(existing.stream()
                    .filter(grant -> !permissionIds.contains(grant.getPermission().getPermissionId())).toList());
        }
        final var tenant = TenantContextHolder.getTenantId();
        final Role role = entities.getReference(Role.class, roleId);
        grants.saveAll(additions.stream().map(permission -> new RolePermission(tenant, role, permission)).toList());
        TransactionHelper.afterCommit(() -> rbac.removeRolePermission(List.of(roleCode), tenant));
    }

    private boolean isResource(Permission permission) {
        return !"DATA".equals(permission.getResourceType()) && !"ABAC".equals(permission.getResourceType());
    }
}
