package com.github.zeng.alt.tenant.local;

import com.github.zeng.alt.tenant.api.TenantConnectionDto;
import com.github.zeng.alt.tenant.api.TenantDataSourceResolver;
import io.vavr.control.Option;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 运行连接只向服务同步身份开放，不向普通 JWT 用户开放。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class TenantConnectionEndpointTest {
    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void rejectsUserIdentitiesAndAcceptsOnlyServiceAuthentication() {
        final var beans = new StaticListableBeanFactory();
        beans.addBean("resolver", (TenantDataSourceResolver) key -> Option.of(new TenantConnectionDto(
                "jdbc:h2:mem:internal", "sa", "private-password", "org.h2.Driver"
        )));
        final var endpoint = new TenantConnectionEndpoint(beans.getBeanProvider(TenantDataSourceResolver.class));
        final var anonymous = new MockHttpServletResponse();
        assertThat(endpoint.get("managed", anonymous).getCode()).isEqualTo(403);
        assertThat(anonymous.getStatus()).isEqualTo(403);
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("admin", null, List.of())
        );
        final var denied = new MockHttpServletResponse();
        assertThat(endpoint.get("managed", denied).getData()).isNull();
        assertThat(denied.getStatus()).isEqualTo(403);
        SecurityContextHolder.getContext().setAuthentication(new com.github.zeng.alt.feign.security.ServiceCallAuthentication("workflow",
                com.github.zeng.alt.feign.api.ServiceCallMode.SERVICE, io.vavr.control.Option.none(),
                io.vavr.control.Option.none()));
        final var response = new MockHttpServletResponse();
        final var connection = endpoint.get("managed", response);
        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(connection.getCode()).isEqualTo(200);
        assertThat(connection.getData().password()).isEqualTo("private-password");
    }
}
