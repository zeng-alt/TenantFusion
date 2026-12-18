package com.github.zeng.alt.security.rbac.serve.locator;

import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.security.rbac.serve.repository.RbacResourceService;
import com.github.zeng.alt.tenant.api.TenantDetail;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Set;

/**
 * Servlet 环境权限定位器。
 *
 * <p>{@link com.github.zeng.alt.security.rbac.serve.locator.ReactivePermissionLocator} 的同步版本。
 * 根据认证主体的角色信息，从 {@link RbacResourceService} 查询用户拥有的全部权限标识集合。
 * 优先使用 {@link SecurityUser#getCurrentRole()}（当前激活角色），否则使用全部角色。</p>
 */
public class PermissionLocator {

    private final RbacResourceService rbacResourceService;

    public PermissionLocator(RbacResourceService rbacResourceService) {
        this.rbacResourceService = rbacResourceService;
    }

    /**
     * 根据认证主体查询其拥有的权限标识。
     *
     * @param principal 认证主体
     * @return 权限标识集合
     */
    public Set<String> findPermissions(Object principal) {
        final String tenant = principal instanceof TenantDetail detail ? detail.getTenantName() : "";
        if (principal instanceof SecurityUser user) {
            return rbacResourceService.findRolePermission(user.selectedRoleCodes(), user.getId(), tenant);
        }
        if (principal instanceof UserDetails user) {
            final var roles = user.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList();
            return rbacResourceService.findRolePermission(roles, null, tenant);
        }
        return Set.of();
    }

    /**
     * 加载当前认证用户的权限集合。
     *
     * @param authentication 当前认证信息
     * @return 用户拥有的权限标识集合
     */
    public Set<String> load(Authentication authentication) {
        if (!authentication.isAuthenticated()) {
            return Set.of();
        }
        return findPermissions(authentication.getPrincipal());
    }
}
