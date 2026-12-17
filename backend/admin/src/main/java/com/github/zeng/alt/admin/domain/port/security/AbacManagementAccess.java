package com.github.zeng.alt.admin.domain.port.security;

/**
 * ABAC 管理用例的当前租户和方法权限边界。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public interface AbacManagementAccess {
    String requireTenant(String authority);

    String requireRoleGrantTenant();

    void requireLocalEditorService(String serviceId);

    Long requireLocalPermissionId(String permission);

    Long requirePermissionId(String serviceId, String permission);
}
