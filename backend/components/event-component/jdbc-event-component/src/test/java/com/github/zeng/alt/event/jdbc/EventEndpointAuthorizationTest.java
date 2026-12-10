package com.github.zeng.alt.event.jdbc;

import com.github.zeng.alt.feign.security.ServiceCallRulesCustomizer;
import com.github.zeng.alt.feign.security.ServiceCallSecurityAutoConfiguration;
import com.github.zeng.alt.security.api.AuthorizationConstraint;
import com.github.zeng.alt.security.api.AuthorizationManagerProvider;
import com.github.zeng.alt.security.core.SecurityAutoConfiguration;
import com.github.zeng.alt.security.core.web.config.WebSecurityAutoConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authorization.AuthenticatedAuthorizationManager;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 使用真实过滤器链验证内部事件端点与输入边界。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class EventEndpointAuthorizationTest {
    @Test
    void returnsTheSharedPaginationEnvelopeAndSeparateStatistics() {
        runner().run(context -> {
            final var service = context.getBean(EventManagementService.class);
            when(service.page(any())).thenReturn(
                    com.github.zeng.alt.api.rest.PageRestResponse.of(java.util.List.of(), 35, 10, 2));
            when(service.countByStatus(any())).thenReturn(java.util.Map.of("FAILED", 3L));
            final var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
            mvc.perform(service(post("/internal/events/search")).contentType("application/json")
                            .content("{\"pageNo\":2,\"pageSize\":10}"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.status").value(200))
                    .andExpect(jsonPath("$.data.total").value(35))
                    .andExpect(jsonPath("$.data.pageNum").value(2))
                    .andExpect(jsonPath("$.data.pageSize").value(10))
                    .andExpect(jsonPath("$.data.pageData").isArray())
                    .andExpect(jsonPath("$.data.records").doesNotExist());
            mvc.perform(service(post("/internal/events/statistics")).contentType("application/json")
                            .content("{\"pageNo\":1,\"pageSize\":10}"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.FAILED").value(3));
        });
    }

    @Test
    void authenticatesSharedServiceCredentialsButRejectsAnonymousAndRegularUsers() {
        runner().run(context -> {
            final var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
            mvc.perform(get("/internal/events/source")).andExpect(status().isUnauthorized());
            mvc.perform(get("/internal/events/source").with(user("admin"))).andExpect(status().isForbidden());
            mvc.perform(service(get("/internal/events/source"))).andExpect(status().isOk())
                    .andExpect(jsonPath("$.schema").value("event_test"));
            mvc.perform(get("/internal/events/source").header("X-Service-Client", "admin")
                            .header("X-Service-Key", "wrong").header("X-Service-Target", "event-test")
                            .header("X-Service-Mode", "SERVICE"))
                    .andExpect(status().isUnauthorized());
            verifyNoInteractions(context.getBean(EventManagementService.class));
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"kind\":\"OTHER\",\"pageNo\":1,\"pageSize\":20}",
            "{\"pageNo\":0,\"pageSize\":20}",
            "{\"pageNo\":1,\"pageSize\":101}",
            "{\"pageNo\":1,\"pageSize\":20,\"from\":\"2026-11-02T00:00:00Z\",\"to\":\"2026-11-01T00:00:00Z\"}"
    })
    void rejectsInvalidQueriesBeforeAccessingStorage(String body) {
        runner().run(context -> {
            MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build()
                    .perform(service(post("/internal/events/search")).contentType("application/json").content(body))
                    .andExpect(status().isBadRequest());
            verifyNoInteractions(context.getBean(EventManagementService.class));
        });
    }

    private WebApplicationContextRunner runner() {
        return new WebApplicationContextRunner().withConfiguration(AutoConfigurations.of(
                        SecurityAutoConfiguration.class, WebSecurityAutoConfiguration.class,
                        ServiceCallSecurityAutoConfiguration.class))
                .withUserConfiguration(Endpoints.class)
                .withPropertyValues("security.username-login.enabled=false", "spring.application.name=event-test",
                        "feign.service.shared-credential=test-key")
                .withBean(AuthenticationManager.class, () -> authentication -> authentication);
    }

    private MockHttpServletRequestBuilder service(MockHttpServletRequestBuilder request) {
        return request.header("X-Service-Client", "admin").header("X-Service-Key", "test-key")
                .header("X-Service-Target", "event-test").header("X-Service-Mode", "SERVICE");
    }

    @Configuration(proxyBeanMethods = false)
    @EnableWebMvc
    @Import(EventManagementEndpoint.class)
    static class Endpoints {
        @Bean
        tools.jackson.databind.ObjectMapper objectMapper() {
            return tools.jackson.databind.json.JsonMapper.builder().build();
        }

        @Bean
        EventSourceVO source() {
            return new EventSourceVO("event-test", "event_test", "event_test.event_publication", "event_test.outbox_record");
        }

        @Bean
        EventManagementService service() {
            return mock(EventManagementService.class);
        }

        @Bean
        AuthorizationManagerProvider<RequestAuthorizationContext> authenticatedUsers() {
            return () -> AuthenticatedAuthorizationManager.authenticated();
        }

        @Bean
        ServiceCallRulesCustomizer rules() {
            return new EventJdbcAutoConfiguration().eventServiceRules();
        }

        @Bean
        AuthorizationConstraint<RequestAuthorizationContext> internalAccess() {
            return new EventJdbcAutoConfiguration().eventInternalAccessConstraint();
        }
    }
}
