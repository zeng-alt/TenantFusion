package com.github.zeng.alt.admin.infrastructure.config;

import com.github.zeng.alt.admin.infrastructure.security.AdminAbacAuthorizationConstraint;
import com.github.zeng.alt.admin.infrastructure.security.AdminAbacService;
import com.github.zeng.alt.admin.infrastructure.security.AdminSecurityExceptionAdvice;
import com.github.zeng.alt.config.ConfigSourceTemplate;
import com.github.zeng.alt.config.model.ConfigItemDTO;
import com.github.zeng.alt.config.server.controller.ConfigClientController;
import com.github.zeng.alt.config.server.controller.ConfigLongPollController;
import com.github.zeng.alt.config.server.controller.ConfigManageController;
import com.github.zeng.alt.config.server.listener.ConfigLongPollManager;
import com.github.zeng.alt.config.server.service.ConfigManageService;
import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.security.api.AuthorizationManagerProvider;
import org.springframework.security.authorization.AuthenticatedAuthorizationManager;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import static org.assertj.core.api.Assertions.assertThat;
import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.security.core.SecurityAutoConfiguration;
import com.github.zeng.alt.security.core.web.config.WebSecurityAutoConfiguration;
import com.github.zeng.alt.security.rbac.serve.router.RouteTemplateManager;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import io.vavr.control.Either;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 实际安全链和 MVC 下的配置服务凭据与平台管理权限。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class PlatformConfigHttpAuthorizationTest {
    @AfterEach
    void clearContext() {
        UserContextHolder.clear();
        TenantContextHolder.clear();
    }

    @Test
    void allowsScopedServiceConfigurationReadsWithoutUserAuthorization() {
        runner().run(context -> {
            final var mvc = mvc(context);
            mvc.perform(get("/api/config/fetch").header("X-Service-Client", "workflow")
                    .header("X-Service-Key", "test-key").header("X-Service-Target", "admin").header("X-Service-Mode", "SERVICE").param("appCode", "workflow"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.data[0].content").value("true"));
            mvc.perform(get("/api/config/fetch/enabled").header("X-Service-Client", "workflow")
                    .header("X-Service-Key", "test-key").header("X-Service-Target", "admin").header("X-Service-Mode", "SERVICE").param("appCode", "workflow"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.data.content").value("true"));
            verifyNoInteractions(context.getBean(AdminAbacService.class), context.getBean(RouteTemplateManager.class));
        });
    }

    @Test
    void authenticatesLongPollingIncludingItsAsyncResponse() {
        runner().run(context -> {
            final var mvc = mvc(context);
            final var result = mvc.perform(post("/api/config/listener").header("X-Service-Client", "workflow")
                    .header("X-Service-Key", "test-key").header("X-Service-Target", "admin").header("X-Service-Mode", "SERVICE").param("appCode", "workflow")
                    .param("listenTimeoutMs", "30000"))
                    .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.request().asyncStarted())
                    .andReturn();
            context.getBean(ConfigLongPollManager.class).notifyClients("workflow", List.of());
            mvc.perform(asyncDispatch(result)).andExpect(status().isOk()).andExpect(content().json("[]"));
            verifyNoInteractions(context.getBean(AdminAbacService.class), context.getBean(RouteTemplateManager.class));
        });
    }

    @ParameterizedTest
    @CsvSource({
        "GET,/api/config/fetch",
        "GET,/api/config/fetch/enabled",
        "POST,/api/config/listener",
        "GET,/api/config/admin/app",
        "POST,/api/config/admin/config",
        "PUT,/api/config/admin/config/1",
        "DELETE,/api/config/admin/config/1",
        "POST,/api/config/fetch",
        "GET,/api/config/listener",
        "GET,/api/config/fetch/enabled/extra"
    })
    void keepsManagementAndUnmatchedRequestsProtected(String method, String path) {
        runner().run(context -> {
            mvc(context).perform(request(HttpMethod.valueOf(method), path)).andExpect(status().isUnauthorized());
            verifyNoInteractions(context.getBean(ConfigManageService.class));
        });
    }

    @ParameterizedTest
    @CsvSource({"master,7,403", "t001,1,403", "master,1,200"})
    void allowsOnlyPlatformAdministratorsToManageConfiguration(String tenant, String id, int expectedStatus) {
        runner().run(context -> {
            final var user = SecurityUser.withUsername("user").id(id).tenant(tenant).password("unused").roles().build();
            final var authenticated = UsernamePasswordAuthenticationToken.authenticated(user, null, List.of());
            TenantContextHolder.setTenantId("t002");
            mvc(context).perform(get("/api/config/admin/app").with(authentication(authenticated)))
                    .andExpect(status().is(expectedStatus));
            verify(context.getBean(ConfigManageService.class), times(expectedStatus == 200 ? 1 : 0)).listApps();
        });
    }

    @ParameterizedTest
    @CsvSource({"master,1,200", "master,7,403", "t002,1,403"})
    void delegatedUsersStillRequirePlatformAdministrator(String tenant, String id, int expectedStatus) {
        final var strings = mock(com.github.zeng.alt.storage.CacheStringOperations.class);
        final var storage = mock(com.github.zeng.alt.storage.StorageTemplate.class);
        final var cache = new java.util.HashMap<String, String>();
        when(storage.opsForString()).thenReturn(strings);
        when(strings.hasKey(anyString())).thenAnswer(call -> cache.containsKey(call.getArgument(0)));
        when(strings.get(anyString(), org.mockito.ArgumentMatchers.eq(String.class)))
                .thenAnswer(call -> cache.get(call.getArgument(0)));
        org.mockito.Mockito.doAnswer(call -> { cache.put(call.getArgument(0), call.getArgument(1)); return null; })
                .when(strings).set(anyString(), any(), any(java.time.Duration.class));
        runner().withBean(com.github.zeng.alt.storage.StorageTemplate.class, () -> storage)

                .run(context -> {
                    final var user = SecurityUser.builder().id(id).username("user").tenant(tenant).build();
                    user.setActiveTenant("t002");
                    final var original = UsernamePasswordAuthenticationToken.authenticated(user, null, List.of());
                    original.setDetails(new com.github.zeng.alt.feign.api.VerifiedUserSession("jwt:session",
                            java.time.Instant.now().plusSeconds(300)));
                    cache.put("jwt:session", "active"); UserContextHolder.setAuthentication(original);
                    final String ticket = context.getBean(com.github.zeng.alt.feign.security.StorageUserTicketTemplate.class)
                            .getUserTicket().get();
                    UserContextHolder.clear();
                    mvc(context).perform(get("/api/config/admin/app")
                            .header("X-Service-Client", "workflow").header("X-Service-Key", "test-key")
                            .header("X-Service-Target", "admin").header("X-Service-Mode", "USER")
                            .header("X-Service-User-Ticket", ticket))
                            .andExpect(status().is(expectedStatus));
                    verify(context.getBean(ConfigManageService.class), times(expectedStatus == 200 ? 1 : 0)).listApps();
                    verify(context.getBean(AdminAbacService.class)).authorizeHttp(any(), anyString(), anyString());
                });
    }

    @ParameterizedTest
    @CsvSource({"unknown,test-key", "workflow,wrong-key", "workflow,''", "'',test-key"})
    void rejectsInvalidCredentials(String client, String key) {
        runner().run(context -> mvc(context).perform(get("/api/config/fetch").param("appCode", "workflow")
                .header("X-Service-Client", client).header("X-Service-Key", key).header("X-Service-Target", "admin").header("X-Service-Mode", "SERVICE"))
                .andExpect(status().isUnauthorized()));
    }

    @Test
    void rejectsReadingAndListeningToAnUnpermittedApplication() {
        runner().run(context -> {
            final var mvc = mvc(context);
            mvc.perform(get("/api/config/fetch").param("appCode", "admin")
                    .header("X-Service-Client", "workflow").header("X-Service-Key", "test-key").header("X-Service-Target", "admin").header("X-Service-Mode", "SERVICE"))
                    .andExpect(status().isForbidden());
            mvc.perform(post("/api/config/listener").param("appCode", "admin").param("listenTimeoutMs", "30000")
                    .header("X-Service-Client", "workflow").header("X-Service-Key", "test-key").header("X-Service-Target", "admin").header("X-Service-Mode", "SERVICE"))
                    .andExpect(status().isForbidden());
        });
    }

    @ParameterizedTest
    @CsvSource({"GET,/api/config/admin/app", "POST,/api/config/admin/config", "PUT,/api/config/admin/config/1",
        "DELETE,/api/config/admin/config/1", "POST,/api/config/fetch", "GET,/api/config/listener"})
    void serviceCredentialsCannotAuthorizeManagementOrOtherMethods(String method, String path) {
        runner().run(context -> mvc(context).perform(request(HttpMethod.valueOf(method), path)
                .param("appCode", "workflow").header("X-Service-Client", "workflow")
                .header("X-Service-Key", "test-key").header("X-Service-Target", "admin").header("X-Service-Mode", "SERVICE")).andExpect(status().isForbidden()));
    }

    @Test
    void serviceAuthenticationNeverBecomesAPlatformAdministrator() {
        runner().run(context -> {
            final var service = new com.github.zeng.alt.feign.security.ServiceCallAuthentication(new com.github.zeng.alt.feign.api.ServiceCredentialDto("workflow", "62af8704764faf8ea82fc61ce9c4c3908b6cb97d463a634e9e587d7c885db0ef", true, java.util.Set.of(), java.util.Map.of()),
                    com.github.zeng.alt.feign.api.ServiceCallMode.SERVICE, io.vavr.control.Option.none(), io.vavr.control.Option.none());
            mvc(context).perform(get("/api/config/admin/app").with(authentication(service)))
                    .andExpect(status().isForbidden());
            verifyNoInteractions(context.getBean(ConfigManageService.class));
        });
    }

    @Test
    void unregisteredServicesCannotReadConfiguration() {
        runner().withAllowBeanDefinitionOverriding(true).withBean(com.github.zeng.alt.feign.api.ServiceCredentialTemplate.class, () -> {
            final var registry = mock(com.github.zeng.alt.feign.api.ServiceCredentialTemplate.class);
            when(registry.getDetail(anyString())).thenReturn(Either.right(io.vavr.control.Option.none()));
            return registry;
        }).run(context -> mvc(context).perform(get("/api/config/fetch").param("appCode", "workflow")
                .header("X-Service-Client", "workflow").header("X-Service-Key", "test-key")
                .header("X-Service-Target", "admin").header("X-Service-Mode", "SERVICE"))
                .andExpect(status().isUnauthorized()));
    }

    private WebApplicationContextRunner runner() {
        return new WebApplicationContextRunner().withConfiguration(AutoConfigurations.of(
            SecurityAutoConfiguration.class, WebSecurityAutoConfiguration.class,
            com.github.zeng.alt.feign.security.ServiceCallSecurityAutoConfiguration.class
        )).withUserConfiguration(Endpoints.class)
                .withBean(com.github.zeng.alt.feign.api.ServiceCredentialTemplate.class, this::credentials)
                .withPropertyValues("security.username-login.enabled=false", "security.context.admin.tenant=master",
                        "spring.application.name=admin")
                .withBean(AuthenticationManager.class, () -> authentication -> authentication);
    }

    private com.github.zeng.alt.feign.api.ServiceCredentialTemplate credentials() {
        final var registry = org.mockito.Mockito.mock(com.github.zeng.alt.feign.api.ServiceCredentialTemplate.class);
        final var account = new com.github.zeng.alt.feign.api.ServiceCredentialDto("workflow", "62af8704764faf8ea82fc61ce9c4c3908b6cb97d463a634e9e587d7c885db0ef", true, java.util.Set.of("config:read", "config:manage"), java.util.Map.of("apps", java.util.Set.of("workflow")));
        org.mockito.Mockito.when(registry.getDetail(org.mockito.ArgumentMatchers.anyString()))
                .thenAnswer(call -> io.vavr.control.Either.right(io.vavr.control.Option.of(
                        "workflow".equals(call.getArgument(0)) ? account : null)));
        return registry;
    }

    private MockMvc mvc(WebApplicationContext context) {
        return MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    /**
     * 使用实际配置控制器和宿主权限边界，替换持久化及用户权限查询。
     *
     * @author zeng-alt
     * @since 0.0.1-SNAPSHOT
     */
    @Configuration(proxyBeanMethods = false)
    @EnableWebMvc
    @Import({PlatformConfigConfiguration.class, ConfigClientController.class, ConfigLongPollController.class,
        ConfigManageController.class, AdminAbacAuthorizationConstraint.class, AdminSecurityExceptionAdvice.class})
    static class Endpoints {
        @Bean
        AuthorizationManagerProvider<RequestAuthorizationContext> authenticatedTestUsers() {
            return () -> AuthenticatedAuthorizationManager.authenticated();
        }

        @Bean
        ObjectMapper objectMapper() {
            return JsonMapper.builder().build();
        }

        @Bean
        ConfigSourceTemplate configSourceTemplate() {
            return appCode -> Either.right(List.of(new ConfigItemDTO("enabled", "DEFAULT_GROUP", "true", "text")));
        }

        @Bean
        ConfigLongPollManager configLongPollManager() {
            return new ConfigLongPollManager();
        }

        @Bean
        ConfigManageService configManageService() {
            final var manage = mock(ConfigManageService.class);
            when(manage.listApps()).thenReturn(List.of());
            return manage;
        }

        @Bean
        AdminAbacService adminAbacService() {
            final var service = mock(AdminAbacService.class);
            when(service.authorizeHttp(any(), anyString(), anyString())).thenReturn(Either.right(true));
            return service;
        }

        @Bean
        RouteTemplateManager routeTemplateManager() {
            final var routes = mock(RouteTemplateManager.class);
            when(routes.match(anyString(), anyString())).thenReturn("/api/config/admin/app");
            return routes;
        }
    }
}
