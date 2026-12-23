package com.github.zeng.alt.admin.infrastructure.security;

import com.github.zeng.alt.admin.interfaces.rest.LoginLogController;
import com.github.zeng.alt.admin.interfaces.rest.OperLogController;
import com.github.zeng.alt.feign.security.ServiceCallSecurityAutoConfiguration;
import com.github.zeng.alt.notification.Notification;
import com.github.zeng.alt.notification.NotificationApi;
import com.github.zeng.alt.notification.longpolling.LongPollingNotificationAutoConfiguration;
import com.github.zeng.alt.notification.server.InboxRecipient;
import com.github.zeng.alt.notification.server.NotificationController;
import com.github.zeng.alt.notification.server.NotificationServerAutoConfiguration;
import com.github.zeng.alt.notification.server.NotificationStore;
import com.github.zeng.alt.log.jpa.repository.LogRepository;
import com.github.zeng.alt.log.jpa.repository.LoginLogRepository;
import com.github.zeng.alt.security.abac.server.config.AbacServerAutoConfiguration;
import com.github.zeng.alt.security.abac.server.spi.AbacPolicyRepository;
import com.github.zeng.alt.security.api.AuthorizationConstraint;
import com.github.zeng.alt.security.api.HttpResource;
import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.security.core.SecurityAutoConfiguration;
import com.github.zeng.alt.security.core.web.config.WebSecurityAutoConfiguration;
import com.github.zeng.alt.security.jwt.JwtAuthAutoConfiguration;
import com.github.zeng.alt.security.jwt.JwtStorage;
import com.github.zeng.alt.security.jwt.JwtTokenProvider;
import com.github.zeng.alt.security.rbac.serve.config.RbacWebAutoConfiguration;
import com.github.zeng.alt.security.rbac.serve.repository.RbacResourceService;
import com.github.zeng.alt.security.rbac.serve.router.RouteTemplateManager;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import io.vavr.control.Either;
import io.vavr.control.Option;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 日志接口的 JWT、管理员授权和 URL RBAC 回归。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class AdminHttpAuthorizationTest {
    @AfterEach
    void clearContexts() {
        SecurityContextHolder.clearContext();
        TenantContextHolder.clear();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/v1/log/login/list", "/v1/log/login/42", "/v1/log/oper/list", "/v1/log/oper/42"})
    void adminIdCanReadLogsWithoutRegisteredHttpPermissions(String path) {
        final SecurityUser admin = user("1");
        runner(admin).run(context -> {
            mvc(context).perform(get(path).header("Authorization", bearer(context, admin))).andExpect(status().isOk());
            verifyNoInteractions(context.getBean(RbacResourceService.class));
        });
    }

    @Test
    void configuredCurrentAdminRoleAlsoBypassesHttpPermissions() {
        final SecurityUser admin = user("7");
        final var role = new SimpleGrantedAuthority("ADMIN");
        admin.getRoles().add(role);
        admin.setCurrentRole(role);
        runner(admin).run(context -> {
            mvc(context).perform(get("/v1/log/oper/list").header("Authorization", bearer(context, admin)))
                    .andExpect(status().isOk());
            verifyNoInteractions(context.getBean(RbacResourceService.class));
        });
    }

    @Test
    void ordinaryUserStillNeedsHttpPermissions() {
        final SecurityUser user = user("7");
        runner(user).run(context -> {
            mvc(context).perform(get("/v1/log/oper/list").header("Authorization", bearer(context, user)))
                    .andExpect(status().isForbidden());
            verifyNoInteractions(context.getBean(LogRepository.class));
        });
    }

    @Test
    void permitSettingAllowsLoggedInUserToAccessUnregisteredRoute() {
        final SecurityUser user = user("7");
        runner(user).withPropertyValues("security.rbac.unmatched-url-policy=PERMIT").run(context -> {
            mvc(context).perform(get("/v1/log/oper/list").header("Authorization", bearer(context, user)))
                    .andExpect(status().isOk());
            verify(context.getBean(RbacResourceService.class)).findPermission(eq("t001"), any(HttpResource.class));
        });
    }

    @Test
    void checksRegisteredHttpPermissionOnce() {
        final SecurityUser user = user("7");
        runner(user).run(context -> {
            final RbacResourceService rbac = context.getBean(RbacResourceService.class);
            when(rbac.findPermission(eq("t001"), any(HttpResource.class))).thenReturn("log:read");
            when(rbac.findRolePermission(any(), eq("7"), eq("t001"))).thenReturn(Set.of("log:read"));
            mvc(context).perform(get("/v1/log/oper/list").header("Authorization", bearer(context, user)))
                    .andExpect(status().isOk());
            verify(rbac).findPermission(eq("t001"), any(HttpResource.class));
            verify(rbac).findRolePermission(any(), eq("7"), eq("t001"));
        });
    }

    @Test
    void disabledAdminExemptionUsesOrdinaryAuthorization() {
        final SecurityUser admin = user("1");
        runner(admin).withPropertyValues("security.context.admin.enabled=false").run(context -> {
            mvc(context).perform(get("/v1/log/oper/list").header("Authorization", bearer(context, admin)))
                    .andExpect(status().isForbidden());
            verifyNoInteractions(context.getBean(LogRepository.class));
        });
    }

    @Test
    void adminUsesJwtIdentityWithoutReloadingUserDetails() {
        final SecurityUser admin = user("1");
        final var users = mock(UserDetailsService.class);
        runner(admin).withAllowBeanDefinitionOverriding(true).withBean(UserDetailsService.class, () -> users)
                .run(context -> {
                    mvc(context).perform(get("/v1/log/oper/list").header("Authorization", bearer(context, admin)))
                            .andExpect(status().isOk());
                    verifyNoInteractions(users);
                });
    }

    @Test
    void revokedAdminCannotUseItsJwt() {
        final SecurityUser admin = user("1");
        runner(admin).run(context -> {
            when(context.getBean(JwtStorage.class).hasToken(anyString())).thenReturn(false);
            mvc(context).perform(get("/v1/log/oper/list").header("Authorization", bearer(context, admin)))
                    .andExpect(status().isUnauthorized());
            verifyNoInteractions(context.getBean(LogRepository.class));
        });
    }

    @Test
    void adminRoleCannotSwitchTenantsWithoutPlatformIdentity() {
        final SecurityUser admin = user("1");
        runner(admin).run(context -> {
            mvc(context).perform(get("/v1/log/oper/list").header("Authorization", bearer(context, admin))
                            .header("X-Active-Tenant", "other"))
                    .andExpect(status().isForbidden());
            verifyNoInteractions(context.getBean(LogRepository.class), context.getBean(RbacResourceService.class));
        });
    }

    @Test
    void adminStillRequiresOtherGlobalConstraints() {
        final SecurityUser admin = user("1");
        runner(admin).withUserConfiguration(DenyingConstraints.class).run(context -> {
            mvc(context).perform(get("/v1/log/oper/list").header("Authorization", bearer(context, admin)))
                    .andExpect(status().isForbidden());
            verifyNoInteractions(context.getBean(LogRepository.class));
        });
    }

    @Test
    void permitSettingDoesNotAllowAnonymousRequests() {
        runner(user("1")).withPropertyValues("security.rbac.unmatched-url-policy=PERMIT").run(context -> {
            mvc(context).perform(get("/v1/log/oper/list")).andExpect(status().isUnauthorized());
            verifyNoInteractions(context.getBean(LogRepository.class), context.getBean(RbacResourceService.class));
        });
    }

    @Test
    void policyServiceIdentityRemainsLimitedToItsEndpoint() {
        runner(user("1")).withConfiguration(AutoConfigurations.of(AbacServerAutoConfiguration.class, com.github.zeng.alt.feign.security.ServiceCallSecurityAutoConfiguration.class))
                .withBean(AbacPolicyRepository.class, () -> query -> Either.right(List.of()))
                .withPropertyValues("security.abac.server.enabled=true", "feign.service.shared-credential=test-key",
                        "spring.application.name=admin")
                .run(context -> {
                    mvc(context).perform(get("/internal/abac/policies").param("tenant", "t001").param("permission", "read")
                                    .header("X-Service-Client", "workflow").header("X-Service-Key", "test-key").header("X-Service-Target", "admin").header("X-Service-Mode", "SERVICE")
                                    .header("X-Tenant-Id", "t001"))
                            .andExpect(status().isOk());
                    verifyNoInteractions(context.getBean(RbacResourceService.class));
                    mvc(context).perform(get("/v1/log/oper/list")
                                    .header("X-Service-Client", "workflow").header("X-Service-Key", "test-key").header("X-Service-Target", "admin").header("X-Service-Mode", "SERVICE")
                                    .header("X-Tenant-Id", "t001"))
                            .andExpect(status().isForbidden());
                });
    }

    @Test
    void acceptsServiceDeliveryButLimitsInteractiveUsersToTheirOwnInbox() {
        final SecurityUser admin = user("1");
        final var store = mock(NotificationStore.class);
        final var notice = Notification.builder().tenant("t001").recipient("admin")
                .category("copy").subject("抄送").referenceId("p1").build();
        when(store.save(notice)).thenReturn(9007199254740993L);
        runner(admin).withConfiguration(AutoConfigurations.of(
                        NotificationServerAutoConfiguration.class, ServiceCallSecurityAutoConfiguration.class,
                        LongPollingNotificationAutoConfiguration.class))
                .withBean(NotificationStore.class, () -> store)
                .withPropertyValues("spring.application.name=admin", "feign.service.shared-credential=test-key")
                .run(context -> {
                    final var mvc = mvc(context);
                    final String token = bearer(context, admin);
                    final var poll = mvc.perform(get(NotificationController.INBOX + "/poll")
                                    .header("Authorization", token))
                            .andExpect(request().asyncStarted()).andReturn();
                    final var body = context.getBean(ObjectMapper.class).writeValueAsBytes(notice);
                    mvc.perform(post(NotificationApi.SEND_PATH).param("tenant", "t001")
                                    .header("X-Service-Client", "workflow").header("X-Service-Key", "test-key")
                                    .header("X-Service-Target", "admin").header("X-Service-Mode", "SERVICE")
                                    .contentType("application/json").content(body))
                            .andExpect(status().isOk());
                    mvc.perform(asyncDispatch(poll)).andExpect(status().isOk())
                            .andExpect(jsonPath("$.data.id").value("9007199254740993"))
                            .andExpect(jsonPath("$.data.persistent").value(true));
                    mvc.perform(post(NotificationController.INBOX + "/9007199254740993/read")
                                    .header("Authorization", token))
                            .andExpect(status().isOk());
                    verify(store).read(new InboxRecipient("t001", "admin"), 9007199254740993L);
                    mvc.perform(post(NotificationApi.SEND_PATH).param("tenant", "t001")
                                    .header("Authorization", token).contentType("application/json").content(body))
                            .andExpect(status().isForbidden());
                    verify(store).save(notice);
                    mvc.perform(get(NotificationController.INBOX + "/unread").header("Authorization", token)
                                    .param("recipient", "someone-else"))
                            .andExpect(status().isOk());
                    verify(store).unread(new InboxRecipient("t001", "admin"));
                });
    }

    @Test
    void sendsTransientMessageFromAuthenticatedServiceToOnlineUserWithoutSaving() {
        final SecurityUser admin = user("1");
        final var store = mock(NotificationStore.class);
        runner(admin).withConfiguration(AutoConfigurations.of(
                        NotificationServerAutoConfiguration.class, ServiceCallSecurityAutoConfiguration.class,
                        LongPollingNotificationAutoConfiguration.class))
                .withBean(NotificationStore.class, () -> store)
                .withPropertyValues("spring.application.name=admin", "feign.service.shared-credential=test-key")
                .run(context -> {
                    final var mvc = mvc(context);
                    final var poll = mvc.perform(get(NotificationController.INBOX + "/poll")
                                    .header("Authorization", bearer(context, admin)))
                            .andExpect(request().asyncStarted()).andReturn();
                    mvc.perform(post(NotificationApi.SEND_PATH).param("tenant", "t001")
                                    .header("X-Service-Client", "workflow").header("X-Service-Key", "test-key")
                                    .header("X-Service-Target", "admin").header("X-Service-Mode", "SERVICE")
                                    .contentType("application/json").content("""
                                            {"tenant":"t001","recipient":"admin","subject":"导出完成","category":"export",
                                             "content":"报表已生成","targetPath":"/reports","persistent":false}
                                            """))
                            .andExpect(status().isOk());
                    mvc.perform(asyncDispatch(poll)).andExpect(status().isOk())
                            .andExpect(jsonPath("$.data.persistent").value(false))
                            .andExpect(jsonPath("$.data.id").doesNotExist())
                            .andExpect(jsonPath("$.data.content").value("报表已生成"))
                            .andExpect(jsonPath("$.data.targetPath").value("/reports"))
                            .andExpect(jsonPath("$.data.tenant").doesNotExist());
                    verifyNoInteractions(store);
                });
    }

    private WebApplicationContextRunner runner(SecurityUser user) {
        final byte[] secret = new byte[192];
        new SecureRandom().nextBytes(secret);
        return new WebApplicationContextRunner().withConfiguration(AutoConfigurations.of(
                        SecurityAutoConfiguration.class,
                        WebSecurityAutoConfiguration.class,
                        JwtAuthAutoConfiguration.class,
                        RbacWebAutoConfiguration.class
                ))
                .withUserConfiguration(Endpoints.class)
                .withBean(UserDetailsService.class, () -> username -> user)
                .withPropertyValues("security.username-login.enabled=false", "security.jwt-auth.authentication=true",
                        "security.jwt-auth.validation=true", "security.context.admin.code=admin",
                        "security.jwt-auth.base64-secret=" + Base64.getEncoder().encodeToString(secret));
    }

    private MockMvc mvc(WebApplicationContext context) {
        return MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private String bearer(WebApplicationContext context, SecurityUser user) {
        return "Bearer " + context.getBean(JwtTokenProvider.class).createToken(user);
    }

    private SecurityUser user(String id) {
        return SecurityUser.withUsername("admin").id(id).tenant("t001").password("unused").roles().build();
    }

    @Configuration(proxyBeanMethods = false)
    static class DenyingConstraints {
        @Bean
        AuthorizationConstraint<RequestAuthorizationContext> vetoConstraint() {
            return (authentication, request) -> new AuthorizationDecision(false);
        }
    }

    @Configuration(proxyBeanMethods = false)
    @EnableWebMvc
    @Import({LoginLogController.class, OperLogController.class})
    static class Endpoints {
        @Bean
        ObjectMapper objectMapper() {
            return JsonMapper.builder().build();
        }

        @Bean
        JwtStorage jwtStorage() {
            final var storage = mock(JwtStorage.class);
            when(storage.hasToken(anyString())).thenReturn(true);
            return storage;
        }

        @Bean
        LoginLogRepository loginLogs() {
            final var logs = mock(LoginLogRepository.class);
            when(logs.findAll(any(Pageable.class))).thenReturn(Page.empty());
            when(logs.findById(42L)).thenReturn(Option.none());
            return logs;
        }

        @Bean
        LogRepository logs() {
            final var logs = mock(LogRepository.class);
            when(logs.findAll(any(Pageable.class))).thenReturn(Page.empty());
            when(logs.findById(42L)).thenReturn(Option.none());
            return logs;
        }

        @Bean
        RouteTemplateManager routes() {
            return new RouteTemplateManager();
        }

        @Bean
        RbacResourceService rbac() {
            return mock(RbacResourceService.class);
        }

    }
}
