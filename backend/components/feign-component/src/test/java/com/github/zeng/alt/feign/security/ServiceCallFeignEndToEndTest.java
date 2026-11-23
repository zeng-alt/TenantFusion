package com.github.zeng.alt.feign.security;

import com.github.zeng.alt.feign.api.ServiceCall;
import com.github.zeng.alt.feign.api.ServiceCallMode;
import com.github.zeng.alt.feign.api.ServiceCallProperties;
import com.github.zeng.alt.feign.api.UserTicketTemplate;
import com.github.zeng.alt.feign.api.VerifiedUserSession;
import com.github.zeng.alt.feign.client.ServiceCallClientAutoConfiguration;
import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.storage.CacheStringOperations;
import com.github.zeng.alt.storage.StorageTemplate;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.cloud.openfeign.FeignAutoConfiguration;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.cloud.openfeign.clientconfig.FeignClientConfigurer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.access.AccessDeniedHandlerImpl;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.web.bind.annotation.GetMapping;
import tools.jackson.databind.json.JsonMapper;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doAnswer;

/**
 * ServiceCallFeignEndToEndTest 的调用协议与安全边界回归。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class ServiceCallFeignEndToEndTest {
    @Test
    void realFeignSendsServiceOrTicketAndReceiverRestoresUserWithoutOriginalJwt() throws Exception {
        final var cache = new ConcurrentHashMap<String, String>(); cache.put("session", "active");
        final var strings = mock(CacheStringOperations.class);
        when(strings.hasKey(anyString())).thenAnswer(call -> cache.containsKey(call.getArgument(0)));
        when(strings.get(anyString(), eq(String.class))).thenAnswer(call -> cache.get(call.getArgument(0)));
        doAnswer(call -> { cache.put(call.getArgument(0), call.getArgument(1)); return null; })
                .when(strings).set(anyString(), any(), any(Duration.class));
        final var storage = mock(StorageTemplate.class); when(storage.opsForString()).thenReturn(strings);
        final var source = new ServiceCallProperties();
        final var issuer = new StorageUserTicketTemplate(source, storage, JsonMapper.builder().build(), Clock.systemUTC());
        final var target = new ServiceCallProperties();
        final var hashes = mock(com.github.zeng.alt.storage.CacheHashOperations.class);
        final var records = new ConcurrentHashMap<String, Object>();
        when(storage.opsForHash()).thenReturn(hashes);
        when(hashes.get(anyString(), anyString())).thenAnswer(call -> records.get(call.getArgument(1)));
        doAnswer(call -> { records.put(call.getArgument(1), call.getArgument(2)); return null; })
                .when(hashes).put(anyString(), anyString(), any());
        final var registry = new StorageServiceCredentialTemplate(storage, JsonMapper.builder().build());
        final String credential = registry.create(new com.github.zeng.alt.feign.api.ServiceCredentialCmd("workflow",
                Set.of("demo:read"), Map.of())).get().credential();
        final var reader = new StorageUserTicketTemplate(target, storage, JsonMapper.builder().build(), Clock.systemUTC());
        final var beans = new DefaultListableBeanFactory(); beans.registerSingleton("tickets", reader);
        final var policy = new ServiceCallPolicy(List.of(
                new ServiceCallRule(PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.GET, "/service"), ServiceCallMode.SERVICE, "demo:read"),
                new ServiceCallRule(PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.GET, "/user"), ServiceCallMode.USER, "demo:read")),
                beans.getBeanProvider(org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping.class));
        final var filter = new ServiceCallAuthenticationFilter(new ServiceCallAuthenticationResolver(registry, policy, beans.getBeanProvider(UserTicketService.class),
                new org.springframework.mock.env.MockEnvironment().withProperty("spring.application.name", "admin")),
                new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED), new AccessDeniedHandlerImpl());
        final var originalJwt = new AtomicReference<String>();
        final var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            final var request = new MockHttpServletRequest("GET", exchange.getRequestURI().getPath());
            request.setServletPath(exchange.getRequestURI().getPath());
            exchange.getRequestHeaders().forEach((name, values) -> values.forEach(value -> request.addHeader(name, value)));
            originalJwt.set(request.getHeader("Authorization"));
            final var response = new MockHttpServletResponse();
            try {
                filter.doFilter(request, response, (req, res) -> response.getWriter().write(
                        ((ServiceCallAuthentication) UserContextHolder.getAuthentication()).getMode() + ":"
                                + UserContextHolder.getId() + ":" + TenantContextHolder.getTenantId()));
                assertThat(UserContextHolder.getAuthentication()).isNull();
                assertThat(TenantContextHolder.getTenantId()).isNull();
            } catch (jakarta.servlet.ServletException exception) {
                throw new java.io.IOException(exception);
            }
            final byte[] body = response.getContentAsByteArray();
            exchange.sendResponseHeaders(response.getStatus(), body.length);
            try (final var output = exchange.getResponseBody()) { output.write(body); }
        });
        server.start();
        try {
            new ApplicationContextRunner().withUserConfiguration(Application.class)
                    .withConfiguration(AutoConfigurations.of(FeignAutoConfiguration.class, ServiceCallClientAutoConfiguration.class))
                    .withBean(UserTicketTemplate.class, () -> issuer)
                    .withPropertyValues("endpoint.url=http://127.0.0.1:" + server.getAddress().getPort(),
                            "spring.application.name=workflow", "feign.service.credential=" + credential).run(context -> {
                        assertThat(context).hasNotFailed();
                        final var client = context.getBean(Calls.class);
                        final var user = SecurityUser.builder().id("7").username("user").tenant("master").build(); user.setActiveTenant("shop");
                        final var auth = UsernamePasswordAuthenticationToken.authenticated(user, null, List.of());
                        auth.setDetails(new VerifiedUserSession("session", Instant.now().plusSeconds(300)));
                        SecurityContextHolder.getContext().setAuthentication(auth);
                        assertThat(client.service()).isEqualTo("SERVICE:null:null");
                        assertThat(client.user()).isEqualTo("USER:7:shop");
                        assertThat(originalJwt.get()).isNull();
                        cache.remove("session");
                        assertThat(issuer.getUserTicket().isLeft()).isTrue();
                    });
        } finally { server.stop(0); SecurityContextHolder.clearContext(); }
    }

    @Configuration(proxyBeanMethods = false)
    @EnableFeignClients(clients = Calls.class)
    static class Application { }

    @ServiceCall(mode = ServiceCallMode.SERVICE)
    @FeignClient(name = "admin", contextId = "endpoint", url = "${endpoint.url}", configuration = ClientConfiguration.class)
    interface Calls {
        @GetMapping("/service") String service();
        @ServiceCall(mode = ServiceCallMode.USER)
        @GetMapping("/user") String user();
    }

    static class ClientConfiguration {
        @Bean feign.codec.Decoder decoder() { return new feign.codec.StringDecoder(); }
        @Bean FeignClientConfigurer isolated() {
            return new FeignClientConfigurer() {
                @Override public boolean inheritParentConfiguration() { return false; }
            };
        }
    }
}
