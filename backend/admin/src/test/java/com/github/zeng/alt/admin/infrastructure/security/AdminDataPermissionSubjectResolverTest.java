package com.github.zeng.alt.admin.infrastructure.security;

import com.github.zeng.alt.admin.infrastructure.repository.RolePermissionRepository;
import com.github.zeng.alt.security.abac.client.cache.AbacAuthorizationCache;
import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.security.core.properties.SecurityProperties;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * 验证数据范围使用可信主体及其有效角色。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class AdminDataPermissionSubjectResolverTest {
    private final AdminAbacService abac = new AdminAbacService(new SecurityProperties(),
            mock(RolePermissionRepository.class), mock(SecurityOperationCatalog.class), mock(AbacAuthorizationCache.class));
    private final AdminDataPermissionSubjectResolver resolver = new AdminDataPermissionSubjectResolver(abac);

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
        TenantContextHolder.clear();
    }

    @Test
    void shouldUseEffectiveRolesWithoutMethodOrHttpPermission() {
        authenticate(false);
        assertThat(resolver.resolve("read").get().roles()).containsExactlyInAnyOrder("reader", "unrelated");
        assertThat(resolver.resolve("read").get().departmentId().get()).isEqualTo(10L);
    }

    @Test
    void shouldHonorSelectedRoleInsteadOfUnioningOtherRoles() {
        authenticate(true);
        assertThat(resolver.resolve("read").get().roles()).containsExactly("unrelated");
    }

    @Test
    void shouldPreserveAuthenticationRejection() {
        assertThat(resolver.resolve("read").getLeft()).isEqualTo("当前用户未登录或已禁用");
    }

    private void authenticate(boolean selected) {
        final var reader = new SimpleGrantedAuthority("reader");
        final var unrelated = new SimpleGrantedAuthority("unrelated");
        final var user = SecurityUser.withUsername("reader").id("7").tenant("t1").password("unused")
                .roles(reader, unrelated).currentRole(selected ? unrelated : null).build();
        user.setIdentityDepartment(10L);
        UserContextHolder.setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities()));
        TenantContextHolder.setTenantId("t1");
    }
}
