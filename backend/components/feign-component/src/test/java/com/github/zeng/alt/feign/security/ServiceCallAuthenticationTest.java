package com.github.zeng.alt.feign.security;

import com.github.zeng.alt.feign.api.ServiceCallMode;
import com.github.zeng.alt.security.api.SecurityUser;
import io.vavr.control.Option;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * USER 身份保留自定义用户权限，SERVICE 身份不拥有用户权限。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class ServiceCallAuthenticationTest {
    @Test
    void userModePreservesCustomUserAuthoritiesWithoutAddingServiceScopes() {
        final GrantedAuthority authority = () -> "order:read";
        final var user = SecurityUser.builder().id("7").username("user").tenant("master")
                .authorities(authority).build();
        final var authentication = new ServiceCallAuthentication("workflow", ServiceCallMode.USER,
                Option.of(user), Option.of("ticket"));

        assertThat(authentication.getPrincipal()).isSameAs(user);
        assertThat(authentication.getAuthorities()).containsExactly(authority);
        assertThat(authentication.getAuthorities()).extracting(GrantedAuthority::getAuthority)
                .doesNotContain("config:read");
    }

    @Test
    void serviceModeDoesNotAcquireUserAuthorities() {
        final var authentication = new ServiceCallAuthentication("workflow", ServiceCallMode.SERVICE,
                Option.none(), Option.none());

        assertThat(authentication.getPrincipal()).isEqualTo("workflow");
        assertThat(authentication.getAuthorities()).isEmpty();
    }

}
