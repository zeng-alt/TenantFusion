package com.github.zeng.alt.admin.domain.port.security;

/**
 * 获取 DATA 规则管理的租户，并判断角色是否已有系统授权。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public interface DataPermissionRuleAccess {
    String requireTenant();

    boolean isSystemAuthorized(String roleCode);
}
