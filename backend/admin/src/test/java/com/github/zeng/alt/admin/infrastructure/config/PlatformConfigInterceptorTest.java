package com.github.zeng.alt.admin.infrastructure.config;

import com.github.zeng.alt.security.api.AuthHelper;
import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.security.core.properties.SecurityProperties;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 平台配置入口只接受平台管理员，工作租户不影响其作用域。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class PlatformConfigInterceptorTest {
    private final AuthHelper auth = mock(AuthHelper.class);
    private final SecurityProperties properties = new SecurityProperties();

    @AfterEach
    void clearContext() {
        UserContextHolder.clear();
        TenantContextHolder.clear();
    }

    @Test
    void rejectsTenantAdministratorsAndAnonymousCallers() {
        properties.getAdmin().setTenant("master");
        final var interceptor = new PlatformConfigInterceptor(auth, properties);
        assertThatThrownBy(() -> interceptor.preHandle(new MockHttpServletRequest(),
                new MockHttpServletResponse(), new Object())).isInstanceOf(AccessDeniedException.class);
        authenticate("t001");
        when(auth.hasAdmin()).thenReturn(true);
        assertThatThrownBy(() -> interceptor.preHandle(new MockHttpServletRequest(),
                new MockHttpServletResponse(), new Object())).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void acceptsPlatformAdministratorsIndependentlyOfTheActiveWorkTenant() {
        properties.getAdmin().setTenant("master");
        authenticate("master");
        TenantContextHolder.setTenantId("t002");
        when(auth.hasAdmin()).thenReturn(true);
        assertThat(new PlatformConfigInterceptor(auth, properties).preHandle(new MockHttpServletRequest(),
                new MockHttpServletResponse(), new Object())).isTrue();
        when(auth.hasAdmin()).thenReturn(false);
        assertThatThrownBy(() -> new PlatformConfigInterceptor(auth, properties).preHandle(
                new MockHttpServletRequest(), new MockHttpServletResponse(), new Object()))
                .isInstanceOf(AccessDeniedException.class);
    }

    private void authenticate(String tenant) {
        final var user = SecurityUser.builder().id("1").username("admin").tenant(tenant).build();
        UserContextHolder.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(user, null, List.of()));
    }
}
