package com.github.zeng.alt.admin.infrastructure.security;

import com.github.zeng.alt.admin.domain.port.security.AbacManagementAccess;
import com.github.zeng.alt.security.api.AuthHelper;
import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 校验管理入口的租户、操作权限与本地方法元数据。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Component
@RequiredArgsConstructor
public class AbacManagementAccessImpl implements AbacManagementAccess {
    private final AuthHelper auth;
    private final SecuritySubjectResolver users;
    private final SecurityOperationCatalog catalog;

    @Override
    public String requireTenant(String authority) {
        final String tenant = TenantContextHolder.getTenantId();
        final var user = UserContextHolder.getSecurityUser();
        if (tenant == null || user == null
                || (!tenant.equals(user.getTenant()) && !tenant.equals(user.getActiveTenant()))
                || !(auth.hasAdmin() || auth.hasAuthority(authority))) {
            throw new AccessDeniedException("无权管理当前租户的 ABAC 策略");
        }
        return tenant;
    }

    @Override
    public String requireRoleGrantTenant() {
        if (!auth.hasAdmin() || users.getAuthenticatedUser(UserContextHolder.getAuthentication()).isLeft()) {
            throw new AccessDeniedException("无权管理当前租户的方法角色授权");
        }
        return TenantContextHolder.getTenantId();
    }

    @Override
    public void requireLocalEditorService(String serviceId) {
        if (StringUtils.hasText(serviceId) && !catalog.serviceId().equals(serviceId)) {
            throw new AccessDeniedException("当前工作台未加载该服务的 ABAC 方法元数据");
        }
    }

    @Override
    public Long requireLocalPermissionId(String permission) {
        return catalog.findPermission(SecurityOperationKind.ABAC, permission)
                .getOrElseThrow(() -> new AccessDeniedException("未声明该 ABAC 方法权限")).getPermissionId();
    }

    @Override
    public Long requirePermissionId(String serviceId, String permission) {
        return catalog.findPermission(SecurityOperationKind.ABAC, serviceId, permission)
                .getOrElseThrow(() -> new AccessDeniedException("未声明该服务的 ABAC 方法权限")).getPermissionId();
    }
}
