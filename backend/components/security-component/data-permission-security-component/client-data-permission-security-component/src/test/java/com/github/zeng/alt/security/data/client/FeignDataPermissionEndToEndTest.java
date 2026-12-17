package com.github.zeng.alt.security.data.client;

import com.github.zeng.alt.api.rest.RestResponse;
import com.github.zeng.alt.feign.api.ServiceCallHeaders;
import com.github.zeng.alt.feign.api.UserTicketTemplate;
import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.security.data.remote.DataPermissionRemoteApi;
import com.github.zeng.alt.security.data.DataPermissionTemplate;
import com.github.zeng.alt.security.data.annotation.DataPermission;
import com.github.zeng.alt.security.data.annotation.DataResource;
import com.github.zeng.alt.security.data.remote.dto.DataPermissionDefinitionDto;
import com.github.zeng.alt.security.data.remote.dto.DataPermissionDefinitionsCmd;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import com.sun.net.httpserver.HttpServer;
import feign.RequestInterceptor;
import io.vavr.control.Either;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.beans.factory.support.RootBeanDefinition;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 验证真实 Feign 请求只携带内部用户票据，并解码远程范围。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class FeignDataPermissionEndToEndTest {
    @Test
    void publishesOneResourceAcrossQueryMethods() throws Exception {
        final var beans = new DefaultListableBeanFactory();
        beans.registerBeanDefinition("items", new RootBeanDefinition(ItemQueries.class));
        final var client = mock(DataPermissionFeignClient.class);
        final var command = new DataPermissionDefinitionsCmd(List.of(
                new DataPermissionDefinitionDto("item", "商品", "item")));
        when(client.replace(command)).thenReturn(RestResponse.success(true));

        new DataPermissionDefinitionConfiguration().dataPermissionDefinitionPublisher(
                beans, new DefaultResourceLoader(), client
        ).run(new DefaultApplicationArguments());

        verify(client).replace(command);
    }

    @DataResource(value = "item", name = "商品")
    static class Item {
    }

    @DataPermission(resource = Item.class)
    static class ItemQueries {
        public void page() {
        }

        public void getDetail() {
        }
    }

    @Test
    void resolvesScopeAcrossHttpWithUserDelegation() throws Exception {
        final var mode = new AtomicReference<String>();
        final var ticket = new AtomicReference<String>();
        final var authorization = new AtomicReference<String>();
        final var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext(DataPermissionRemoteApi.RESOLVE_PATH, exchange -> {
            mode.set(exchange.getRequestHeaders().getFirst(ServiceCallHeaders.MODE));
            ticket.set(exchange.getRequestHeaders().getFirst(ServiceCallHeaders.TICKET));
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            final byte[] body = """
                    {"code":200,"status":200,"success":true,"time":"2026-12-17 10:00:00","data":{
                     "query":{"tenant":"master","resource":"item","permission":"item"},
                     "scope":{"tenant":"master","userId":"7","all":false,"self":false,"departmentIds":[9],
                              "valuesByColumn":{"WAREHOUSE":["60"]}}}}
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (final var output = exchange.getResponseBody()) {
                output.write(body);
            }
        });
        server.start();
        try {
            verifyRemoteRange(server.getAddress().getPort());
            assertThat(mode.get()).isEqualTo("USER");
            assertThat(ticket.get()).isEqualTo("verified-test-ticket");
            assertThat(authorization.get()).isNull();
        } finally {
            server.stop(0);
        }
    }

    private void verifyRemoteRange(int port) {
        new ApplicationContextRunner().withUserConfiguration(Application.class).withPropertyValues(
                "security.data-permission.client.source=remote",
                "security.data-permission.client.base-url=http://127.0.0.1:" + port,
                "spring.application.name=workflow-application",
                "feign.service.shared-credential=test-only",
                "spring.cloud.refresh.enabled=false"
        ).run(context -> {
            assertThat(context).hasNotFailed();
            final var user = SecurityUser.withUsername("reader").id("7").tenant("master").password("unused").build();
            TenantContextHolder.setTenantId("master");
            UserContextHolder.setAuthentication(
                    UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities()));
            try {
                final var scope = context.getBean(DataPermissionTemplate.class).resource("item")
                        .get().get();
                assertThat(scope.departmentIds()).containsExactly(9L);
                assertThat(scope.valuesByColumn().get("WAREHOUSE")).containsExactly("60");
            } finally {
                UserContextHolder.clear();
                TenantContextHolder.clear();
            }
        });
    }

    @Configuration(proxyBeanMethods = false)
    @EnableAutoConfiguration
    static class Application {
        @Bean
        UserTicketTemplate userTicket() {
            return () -> Either.right("verified-test-ticket");
        }

        @Bean
        RequestInterceptor unrelatedAuthorization() {
            return request -> request.header("Authorization", "Bearer unrelated-token");
        }
    }
}
