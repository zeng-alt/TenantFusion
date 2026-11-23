package com.github.zeng.alt.tenant.local;

import com.github.zeng.alt.tenant.api.TenantConnectionDto;
import com.github.zeng.alt.tenant.api.TenantDataSourceResolver;
import io.vavr.control.Option;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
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
        assertThat(endpoint.get("managed").getStatusCode().value()).isEqualTo(403);
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("admin", null, List.of())
        );
        assertThat(endpoint.get("managed").getStatusCode().value()).isEqualTo(403);
        SecurityContextHolder.getContext().setAuthentication(new com.github.zeng.alt.feign.security.ServiceCallAuthentication(new com.github.zeng.alt.feign.api.ServiceCredentialDto("workflow", "62af8704764faf8ea82fc61ce9c4c3908b6cb97d463a634e9e587d7c885db0ef", true, java.util.Set.of("tenant:connections"), java.util.Map.of()),
                com.github.zeng.alt.feign.api.ServiceCallMode.SERVICE, io.vavr.control.Option.none(),
                io.vavr.control.Option.none()));
        assertThat(endpoint.get("managed").getStatusCode().value()).isEqualTo(200);
        assertThat(endpoint.get("managed").getBody().password()).isEqualTo("private-password");
    }
}
