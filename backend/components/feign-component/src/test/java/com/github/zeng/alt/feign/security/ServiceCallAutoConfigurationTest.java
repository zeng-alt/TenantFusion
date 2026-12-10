package com.github.zeng.alt.feign.security;

import com.github.zeng.alt.feign.api.ServiceCall;
import com.github.zeng.alt.feign.api.ServiceCallMode;
import com.github.zeng.alt.feign.api.VerifiedUserSession;
import com.github.zeng.alt.feign.client.ServiceCallClientAutoConfiguration;
import com.github.zeng.alt.security.api.AuthorizationManagerProvider;
import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.security.core.SecurityAutoConfiguration;
import com.github.zeng.alt.security.core.web.config.WebSecurityAutoConfiguration;
import com.github.zeng.alt.storage.StorageAutoConfiguration;
import com.github.zeng.alt.storage.StorageTemplate;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.cloud.openfeign.FeignAutoConfiguration;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * ServiceCallAutoConfigurationTest 的调用协议与安全边界回归。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class ServiceCallAutoConfigurationTest {
    private final WebApplicationContextRunner runner = new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(SecurityAutoConfiguration.class, WebSecurityAutoConfiguration.class,
                    StorageAutoConfiguration.class, ServiceCallSecurityAutoConfiguration.class))
            .withUserConfiguration(Application.class)
            .withBean(tools.jackson.databind.ObjectMapper.class, () -> tools.jackson.databind.json.JsonMapper.builder().build())
            .withPropertyValues(
                    "security.username-login.enabled=false",
                    "spring.application.name=admin",
                    "feign.service.shared-credential=test-key"
            )
            .withBean(AuthenticationManager.class, () -> authentication -> authentication);

    @AfterEach
    void clean() { SecurityContextHolder.clearContext(); TenantContextHolder.clear(); }

    @Test
    void controllerClassDefaultAndMethodOverrideAreEnforcedAndUserAuthorizationStillRuns() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            final var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
            mvc.perform(get("/service").header("X-Service-Client", "workflow").header("X-Service-Key", "test-key")
                    .header("X-Service-Target", "admin").header("X-Service-Mode", "SERVICE")).andExpect(status().isOk());
            mvc.perform(get("/user").header("X-Service-Client", "workflow").header("X-Service-Key", "test-key")
                    .header("X-Service-Target", "admin").header("X-Service-Mode", "SERVICE")).andExpect(status().isForbidden());
            for (final String id : java.util.List.of("1", "2")) {
                final var user = SecurityUser.builder().id(id).username("user").tenant("master").build();
                final var auth = UsernamePasswordAuthenticationToken.authenticated(user, null, java.util.List.of());
                auth.setDetails(new VerifiedUserSession("session", Instant.now().plusSeconds(300)));
                context.getBean(StorageTemplate.class).opsForString().set("session", "active", Duration.ofMinutes(5));
                SecurityContextHolder.getContext().setAuthentication(auth);
                final String ticket = context.getBean(UserTicketService.class).getUserTicket().get();
                SecurityContextHolder.clearContext();
                mvc.perform(get("/user").header("X-Service-Client", "workflow").header("X-Service-Key", "test-key")
                        .header("X-Service-Target", "admin").header("X-Service-Mode", "USER").header("X-Service-User-Ticket", ticket))
                        .andExpect(status().is(id.equals("1") ? 200 : 403));
            }
        });
    }

    @Test
    void invalidTtlFailsAtStartup() {
        runner.withPropertyValues("feign.service.ticket-ttl=0s").run(context -> assertThat(context).hasFailed());

    }

    @Test
    void missingSharedCredentialRejectsServiceCalls() {
        runner.withPropertyValues("feign.service.shared-credential=").run(context -> {
            final var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
            mvc.perform(get("/service").header("X-Service-Client", "workflow").header("X-Service-Key", "test-key")
                    .header("X-Service-Target", "admin").header("X-Service-Mode", "SERVICE"))
                    .andExpect(status().isUnauthorized());
        });
    }

    @Test
    void disablingProtocolLeavesInboundRequestsToHostSecurity() {
        runner.withPropertyValues("feign.service.enabled=false", "feign.service.shared-credential=shared-key").run(context -> {
            assertThat(context).hasNotFailed().doesNotHaveBean(ServiceCallAuthenticationResolver.class)
                    .doesNotHaveBean(ServiceCallPolicy.class);
            final var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
            final var user = SecurityUser.builder().id("1").username("admin").tenant("master").build();
            final var authenticated = UsernamePasswordAuthenticationToken.authenticated(user, null, java.util.List.of());
            mvc.perform(get("/user").with(authentication(authenticated)).header("X-Service-Key", "unused"))
                    .andExpect(status().isOk());
            mvc.perform(get("/user")).andExpect(status().isUnauthorized());
        });
    }

    @Test
    void sharedCredentialAuthenticatesWithoutARegistryAndStillRestrictsEndpointModes() {
        new WebApplicationContextRunner().withConfiguration(AutoConfigurations.of(SecurityAutoConfiguration.class,
                WebSecurityAutoConfiguration.class, ServiceCallSecurityAutoConfiguration.class))
                .withUserConfiguration(SharedApplication.class)
                .withBean(AuthenticationManager.class, () -> authentication -> authentication)
                .withBean(tools.jackson.databind.ObjectMapper.class, () -> tools.jackson.databind.json.JsonMapper.builder().build())
                .withPropertyValues("security.username-login.enabled=false", "spring.application.name=admin",
                        "feign.service.shared-credential=shared-key")
                .run(context -> {
                    assertThat(context).hasNotFailed().doesNotHaveBean("serviceCredentialTemplate");
                    final var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
                    mvc.perform(get("/service").header("X-Service-Client", "unregistered")
                            .header("X-Service-Key", "shared-key").header("X-Service-Target", "admin")
                            .header("X-Service-Mode", "SERVICE")).andExpect(status().isOk());
                    mvc.perform(get("/service").header("X-Service-Client", "unregistered")
                            .header("X-Service-Key", "wrong-key").header("X-Service-Target", "admin")
                            .header("X-Service-Mode", "SERVICE")).andExpect(status().isUnauthorized());
                    mvc.perform(get("/user").header("X-Service-Client", "unregistered")
                            .header("X-Service-Key", "shared-key").header("X-Service-Target", "admin")
                            .header("X-Service-Mode", "SERVICE")).andExpect(status().isForbidden());
                    mvc.perform(get("/user").header("X-Service-Client", "unregistered")
                            .header("X-Service-Key", "shared-key").header("X-Service-Target", "admin")
                            .header("X-Service-Mode", "USER")).andExpect(status().isUnauthorized());
                    mvc.perform(get("/unregistered").header("X-Service-Client", "unregistered")
                            .header("X-Service-Key", "shared-key").header("X-Service-Target", "admin")
                            .header("X-Service-Mode", "SERVICE")).andExpect(status().isForbidden());
                });
    }

    @Test
    void declarativeRulesRestrictTheCallMode() {
        runner.withPropertyValues("feign.service.rules[0].method=GET", "feign.service.rules[0].path=/declared",
                "feign.service.rules[0].mode=SERVICE").run(context -> {
                    final var request = new org.springframework.mock.web.MockHttpServletRequest("GET", "/declared");
                    request.setServletPath("/declared");
                    assertThat(context.getBean(ServiceCallPolicy.class).resolve(request).get().allows(ServiceCallMode.SERVICE)).isTrue();
                    assertThat(context.getBean(ServiceCallPolicy.class).resolve(request).get().allows(ServiceCallMode.USER)).isFalse();
                });
    }

    @Test
    void oneApplicationReceivesAndSendsAuthenticatedServiceCalls() {
        final var sent = new java.util.concurrent.atomic.AtomicReference<feign.Request>();
        runner.withConfiguration(AutoConfigurations.of(FeignAutoConfiguration.class, ServiceCallClientAutoConfiguration.class))
                .withUserConfiguration(OutgoingCalls.class)
                .withBean(feign.Client.class, () -> (request, options) -> {
                    sent.set(request);
                    return feign.Response.builder().request(request).status(200).headers(java.util.Map.of())
                            .body("peer", java.nio.charset.StandardCharsets.UTF_8).build();
                })

                .run(context -> {
                    assertThat(context).hasNotFailed();
                    final var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
                    mvc.perform(get("/service").header("X-Service-Client", "workflow")
                            .header("X-Service-Key", "test-key").header("X-Service-Target", "admin")
                            .header("X-Service-Mode", "SERVICE")).andExpect(status().isOk());
                    assertThat(context.getBean(PeerCalls.class).get()).isEqualTo("peer");
                    assertThat(sent.get().headers()).containsEntry("X-Service-Client", java.util.List.of("admin"))
                            .containsEntry("X-Service-Target", java.util.List.of("peer"))
                            .containsEntry("X-Service-Key", java.util.List.of("test-key"))
                            .containsEntry("X-Service-Mode", java.util.List.of("SERVICE"))
                            .doesNotContainKeys("Authorization", "X-Service-User-Ticket");
                    assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
                });
    }

    @Configuration(proxyBeanMethods = false)
    @EnableFeignClients(clients = PeerCalls.class)
    static class OutgoingCalls {
    }

    @ServiceCall(mode = ServiceCallMode.SERVICE)
    @FeignClient(name = "peer", url = "http://peer", configuration = PeerConfiguration.class)
    interface PeerCalls {
        @GetMapping("/peer")
        String get();
    }

    static class PeerConfiguration {
        @Bean
        feign.codec.Decoder peerDecoder() {
            return new feign.codec.StringDecoder();
        }
    }

    @Configuration(proxyBeanMethods = false)
    @EnableWebMvc
    @Import(Endpoints.class)
    static class SharedApplication {
    }

    @Configuration(proxyBeanMethods = false)
    @EnableWebMvc
    @Import(Endpoints.class)
    static class Application {
        @Bean
        AuthorizationManagerProvider<RequestAuthorizationContext> userPermissions() {
            return () -> (authentication, context) -> new AuthorizationDecision(
                    authentication.get().getPrincipal() instanceof SecurityUser user && user.getId().equals("1"));
        }
    }

    @RestController
    @ServiceCall(mode = ServiceCallMode.USER)
    static class Endpoints {
        @GetMapping("/user") String user() { return "user"; }
        @GetMapping("/service")
        @ServiceCall(mode = ServiceCallMode.SERVICE)
        String service() { return "service"; }
    }
}
