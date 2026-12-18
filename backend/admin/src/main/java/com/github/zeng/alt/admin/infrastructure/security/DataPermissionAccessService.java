package com.github.zeng.alt.admin.infrastructure.security;

import com.github.zeng.alt.admin.domain.port.query.DataPermissionRoleOptionsVO;
import com.github.zeng.alt.admin.domain.port.security.DataPermissionRuleAccess;
import com.github.zeng.alt.admin.infrastructure.repository.RoleRepository;
import com.github.zeng.alt.security.api.AuthHelper;
import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.security.core.properties.SecurityProperties;
import com.github.zeng.alt.security.data.core.DataPermissionProperties;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.NamedInterface;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

/**
 * 解析数据权限工作台的租户访问条件与系统授权角色。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Service
@NamedInterface("security")
@RequiredArgsConstructor
public class DataPermissionAccessService implements DataPermissionRuleAccess {
    private final SecuritySubjectResolver users;
    private final AuthHelper auth;
    private final SecurityProperties security;
    private final DataPermissionProperties properties;
    private final RoleRepository roles;

    @Override
    public String requireTenant() {
        if (!auth.hasAdmin() || users.getAuthenticatedUser(UserContextHolder.getAuthentication()).isLeft()) {
            throw new AccessDeniedException("无权管理当前租户的数据权限");
        }
        return TenantContextHolder.getTenantId();
    }

    public DataPermissionRoleOptionsVO roleOptions() {
        final String tenant = requireTenant();
        final var administrator = security.getAdmin();
        final var configurableRoles = roles.findOptionsByTenantByAndEnabledTrueOrderByRoleSortAscCodeAsc(tenant)
                .stream().filter(role -> !isSystemAuthorized(role.code())).toList();
        return new DataPermissionRoleOptionsVO(
                configurableRoles, administratorAll(), administrator.getCode(), administrator.getName());
    }

    @Override
    public boolean isSystemAuthorized(String roleCode) {
        return administratorAll() && auth.hasAdminRole(roleCode);
    }

    private boolean administratorAll() {
        return Boolean.TRUE.equals(security.getAdmin().getEnabled()) && properties.isAdministratorAll();
    }
}
