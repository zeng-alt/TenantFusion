package com.github.zeng.alt.admin.infrastructure.security;

import com.github.zeng.alt.admin.infrastructure.entity.Role;
import com.github.zeng.alt.admin.infrastructure.entity.User;
import com.github.zeng.alt.admin.infrastructure.entity.UserRole;
import com.github.zeng.alt.admin.infrastructure.repository.UserRepository;
import com.github.zeng.alt.tenant.api.Tenant;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import com.github.zeng.alt.tenant.api.TenantSingleDataSourceProvider;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 被停用或删除的租户不可继续登录或从 JWT 恢复用户。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class UserDetailsTenantStatusTest {
    @AfterEach
    void clearContext() {
        TenantContextHolder.clear();
    }

    @Test
    void rejectsUnavailableTenantBeforeReadingBusinessUsers() {
        final var users = mock(UserRepository.class);
        final var tenants = mock(TenantSingleDataSourceProvider.class);
        when(tenants.findById("disabled")).thenReturn(Optional.empty());
        final var beans = new StaticListableBeanFactory();
        beans.addBean("tenants", tenants);
        final var service = new UserDetailsServiceImpl(users, beans.getBeanProvider(TenantSingleDataSourceProvider.class));
        TenantContextHolder.setTenantId("disabled");
        assertThatThrownBy(() -> service.loadUserByUsername("user"))
                .isInstanceOf(UsernameNotFoundException.class).hasMessageContaining("租户");
        verifyNoInteractions(users);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void validatesResolvedIdentityWhenDefaultLoginHasNoTenantHeader(boolean enabled) {
        final var users = mock(UserRepository.class);
        final var user = new User();
        user.setUserId(1L);
        user.setUsername("admin");
        user.setPassword("unused");
        user.setTenantBy("master");
        user.setEnabled(true);
        when(users.findByUsername("admin")).thenReturn(Optional.of(user));
        final var tenants = mock(TenantSingleDataSourceProvider.class);
        when(tenants.findById("master")).thenReturn(enabled
                ? Optional.of(Tenant.builder().tenantId("master").build()) : Optional.empty());
        final var beans = new StaticListableBeanFactory();
        beans.addBean("tenants", tenants);
        final var service = new UserDetailsServiceImpl(users, beans.getBeanProvider(TenantSingleDataSourceProvider.class));
        if (enabled) {
            assertThat(service.loadUserByUsername("admin").isEnabled()).isTrue();
            return;
        }
        assertThatThrownBy(() -> service.loadUserByUsername("admin"))
                .isInstanceOf(UsernameNotFoundException.class).hasMessageContaining("租户");
    }

    @Test
    void includesOnlyEnabledRolesInTheAuthenticatedIdentity() {
        final var users = mock(UserRepository.class);
        final var user = new User();
        user.setUserId(7L);
        user.setUsername("user");
        user.setPassword("unused");
        user.setTenantBy("master");
        user.setEnabled(true);
        user.setUserRoles(List.of(membership("reader", true), membership("disabled", false)));
        when(users.findByUsername("user")).thenReturn(Optional.of(user));
        final var service = new UserDetailsServiceImpl(users,
                new StaticListableBeanFactory().getBeanProvider(TenantSingleDataSourceProvider.class));

        assertThat(service.loadUserByUsername("user").getAuthorities())
                .extracting(GrantedAuthority::getAuthority).containsExactly("reader");
    }

    private UserRole membership(String code, boolean enabled) {
        final var role = new Role();
        role.setCode(code);
        role.setEnabled(enabled);
        final var membership = new UserRole();
        membership.setRole(role);
        return membership;
    }
}
