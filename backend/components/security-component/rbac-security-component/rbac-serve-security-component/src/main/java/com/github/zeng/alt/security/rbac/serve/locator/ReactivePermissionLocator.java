package com.github.zeng.alt.security.rbac.serve.locator;

import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.security.rbac.serve.repository.RbacResourceService;
import org.springframework.security.core.Authentication;
import reactor.core.publisher.Mono;

import java.util.Set;

/**
 * Reactive 权限定位器。
 *
 * <p>根据认证主体的角色信息，从 {@link RbacResourceService} 查询用户拥有的全部权限标识集合。
 * 优先使用 {@link SecurityUser#getCurrentRole()}（当前激活角色），否则使用全部角色。</p>
 */
public class ReactivePermissionLocator {

    private final PermissionLocator permissions;

    public ReactivePermissionLocator(RbacResourceService rbacResourceService) {
        permissions = new PermissionLocator(rbacResourceService);
    }

    public Set<String> findPermissions(Object principal) {
        return permissions.findPermissions(principal);
    }

    /**
     * 响应式加载当前认证用户的权限集合。
     *
     * @param authentication 认证信息 Mono
     * @return 用户拥有的权限标识集合
     */
    public Mono<Set<String>> load(Authentication authentication) {
        if (!authentication.isAuthenticated()) {
            return Mono.empty();
        }
        return Mono.just(findPermissions(authentication.getPrincipal()));
    }
}
