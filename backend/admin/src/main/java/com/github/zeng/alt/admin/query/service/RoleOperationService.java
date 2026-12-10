package com.github.zeng.alt.admin.query.service;

import com.github.zeng.alt.admin.infrastructure.entity.Role;
import com.github.zeng.alt.admin.infrastructure.entity.BusinessPermission;
import com.github.zeng.alt.admin.infrastructure.entity.RolePermission;
import com.github.zeng.alt.admin.infrastructure.repository.RolePermissionRepository;
import com.github.zeng.alt.admin.infrastructure.repository.RoleRepository;
import com.github.zeng.alt.admin.infrastructure.security.AdminAbacService;
import com.github.zeng.alt.admin.infrastructure.security.SecurityOperationCatalog;
import com.github.zeng.alt.admin.infrastructure.security.SecurityOperationKind;
import com.github.zeng.alt.security.api.AuthHelper;
import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import io.vavr.control.Either;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 在统一角色权限关系中维护 ABAC 方法授权。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Service
@RequiredArgsConstructor
public class RoleOperationService {
    private final SecurityOperationCatalog catalog;
    private final RolePermissionRepository grants;
    private final RoleRepository roles;
    private final AuthHelper auth;
    private final AdminAbacService users;
    private final BusinessPermissionGrantService businessGrants;

    @Transactional(readOnly = true)
    public Set<String> listRoles(String operation) {
        final String tenant = tenant();
        return grants.listBusinessGrants(tenant, permission(operation).getPermissionId()).stream()
                .map(RolePermission::getRole)
                .filter(role -> Boolean.TRUE.equals(role.getEnabled())).map(Role::getCode)
                .collect(Collectors.toUnmodifiableSet());
    }

    @Transactional(rollbackFor = Exception.class)
    public Either<String, Set<String>> update(String operation, Set<String> roleCodes) {
        final String tenant = tenant();
        final var permission = permission(operation);
        final List<Role> desired = roleCodes.isEmpty() ? List.of() : roles.findByTenantByAndCodeInAndEnabledTrue(tenant, roleCodes);
        if (desired.size() != roleCodes.size()) {
            return Either.left("请选择当前租户的有效角色");
        }
        final var existing = grants.listBusinessGrants(tenant, permission.getPermissionId());
        final var existingRoles = existing.stream().map(grant -> grant.getRole().getId()).collect(Collectors.toSet());
        existing.stream().filter(grant -> !roleCodes.contains(grant.getRole().getCode())).forEach(grants::delete);
        desired.stream().filter(role -> !existingRoles.contains(role.getId()))
                .forEach(role -> businessGrants.grant(tenant, role, permission));
        return Either.right(Set.copyOf(roleCodes));
    }

    private String tenant() {
        if (!auth.hasAdmin() || users.getAuthenticatedUser(UserContextHolder.getAuthentication()).isLeft()) {
            throw new AccessDeniedException("无权管理当前租户的方法角色授权");
        }
        return TenantContextHolder.getTenantId();
    }

    private BusinessPermission permission(String operation) {
        return catalog.findPermission(SecurityOperationKind.ABAC, operation)
                .getOrElseThrow(() -> new AccessDeniedException("未声明该 ABAC 方法权限"));
    }
}
