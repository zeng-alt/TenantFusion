package com.github.zeng.alt.admin.infrastructure.security;

import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import io.vavr.control.Either;
import io.vavr.control.Option;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 验证数据范围使用可信主体及其有效角色。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class AdminDataPermissionSubjectResolverTest {
    private final AdminAbacService abac = mock(AdminAbacService.class);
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
        when(abac.resolvePrincipal()).thenReturn(Either.left("denied"));
        assertThat(resolver.resolve("read").getLeft()).isEqualTo("denied");
    }

    private void authenticate(boolean selected) {
        final var reader = new SimpleGrantedAuthority("reader");
        final var unrelated = new SimpleGrantedAuthority("unrelated");
        final var user = SecurityUser.withUsername("reader").id("7").tenant("t1").password("unused")
                .roles(reader, unrelated, new SimpleGrantedAuthority("removed"))
                .currentRole(selected ? unrelated : null).build();
        UserContextHolder.setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities()));
        TenantContextHolder.setTenantId("t1");
        when(abac.resolvePrincipal()).thenReturn(Either.right(new AbacUserDto(7L, "t1", Option.of(10L), true)));
        when(abac.effectiveRoles(user)).thenReturn(selected ? List.of("unrelated") : List.of("reader", "unrelated"));
    }
}
