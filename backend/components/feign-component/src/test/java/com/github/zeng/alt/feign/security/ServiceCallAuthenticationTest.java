package com.github.zeng.alt.feign.security;

import com.github.zeng.alt.feign.api.ServiceCallMode;
import com.github.zeng.alt.feign.api.ServiceCredentialDto;
import com.github.zeng.alt.security.api.SecurityUser;
import io.vavr.control.Option;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 用户权限支持任意 GrantedAuthority 实现，并与服务权限分别保存。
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
        final var authentication = new ServiceCallAuthentication(service(), ServiceCallMode.USER,
                Option.of(user), Option.of("ticket"));

        assertThat(authentication.getPrincipal()).isSameAs(user);
        assertThat(authentication.getAuthorities()).containsExactly(authority);
        assertThat(authentication.getAuthorities()).extracting(GrantedAuthority::getAuthority)
                .doesNotContain("config:read");
    }

    @Test
    void serviceModeUsesServiceScopesWhenThereIsNoUser() {
        final var authentication = new ServiceCallAuthentication(service(), ServiceCallMode.SERVICE,
                Option.none(), Option.none());

        assertThat(authentication.getPrincipal()).isEqualTo("workflow");
        assertThat(authentication.getAuthorities()).extracting(GrantedAuthority::getAuthority)
                .containsExactly("config:read");
    }

    private ServiceCredentialDto service() {
        return new ServiceCredentialDto("workflow", "unused", true, Set.of("config:read"), Map.of());
    }
}
