package com.github.zeng.alt.admin.infrastructure.event;

import com.github.zeng.alt.admin.infrastructure.security.AdminSecurityExceptionAdvice;
import com.github.zeng.alt.admin.interfaces.rest.EventManageController;
import com.github.zeng.alt.feign.api.ServiceCallMode;
import com.github.zeng.alt.feign.security.ServiceCallAuthentication;
import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.security.core.SecurityAutoConfiguration;
import io.vavr.control.Option;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.cloud.openfeign.FeignAutoConfiguration;
import org.springframework.cloud.openfeign.FeignClientFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 管理入口使用平台身份校验，SERVICE 凭据不获得管理员权限。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class EventManagementAuthorizationTest {
    @ParameterizedTest
    @CsvSource({
            "dev,http://127.0.0.1:8081,http://127.0.0.1:8085",
            "prod,http://workflow-application:8081,http://config-server:8085"
    })
    void feignTargetsUseTheProfileUnlessOverridden(String profile, String workflow, String config) throws Exception {
        final var environment = new MockEnvironment();
        final var loader = new YamlPropertySourceLoader();
        loader.load(profile, new ClassPathResource("application-" + profile + ".yml"))
                .forEach(environment.getPropertySources()::addLast);
        loader.load("common", new ClassPathResource("application.yml"))
                .forEach(environment.getPropertySources()::addLast);
        assertThat(environment.getProperty("spring.profiles.active")).isNull();
        assertThat(environment.getProperty("spring.profiles.default")).isEqualTo("dev");
        final String eventUrl = "alt.event.management.sources.workflow.base-url";
        final String configUrl = "spring.cloud.openfeign.client.config.businessConfig.url";
        assertThat(environment.getProperty(eventUrl)).isEqualTo(workflow);
        assertThat(environment.getProperty(configUrl)).isEqualTo(config);
        environment.setProperty("WORKFLOW_EVENT_URL", "https://workflow.svc.example");
        environment.setProperty("CONFIG_SERVER_URL", "https://config.svc.example");
        assertThat(environment.getProperty(eventUrl)).isEqualTo("https://workflow.svc.example");
        assertThat(environment.getProperty(configUrl)).isEqualTo("https://config.svc.example");
    }

    @Test
    void configuredSourcesShareAFeignContextKnownAtBuildTime() {
        runner().withConfiguration(AutoConfigurations.of(FeignAutoConfiguration.class))
                .withPropertyValues(
                        "alt.event.management.sources.workflow.name=Workflow",
                        "alt.event.management.sources.workflow.service-id=workflow-application",
                        "alt.event.management.sources.workflow.base-url=http://localhost:8081",
                        "alt.event.management.sources.billing.name=Billing",
                        "alt.event.management.sources.billing.service-id=billing-application",
                        "alt.event.management.sources.billing.base-url=http://localhost:8082")
                .run(context -> {
                    final var factory = context.getBean(FeignClientFactory.class);
                    assertThat(factory.getContextNames()).hasSize(1);
                    assertThat(factory.getConfigurations().keySet()).containsAll(factory.getContextNames());
                    final var clients = context.getBean(EventRemoteTemplate.class);
                    assertThat(clients.execute("workflow", Object::toString).get()).contains("http://localhost:8081");
                    assertThat(clients.execute("billing", Object::toString).get()).contains("http://localhost:8082");
                });
    }

    @Test
    void keepsTheSharedPageEnvelopeAndDoesNotDoubleWrapRemoteResponses() {
        runner().run(context -> {
            final var user = SecurityUser.withUsername("tester").id("1").tenant("master").roles().build();
            UserContextHolder.set(UsernamePasswordAuthenticationToken.authenticated(user, null, List.of()));
            final var service = context.getBean(PlatformEventService.class);
            when(service.page(eq("workflow"), any())).thenReturn(io.vavr.control.Either.right(
                    com.github.zeng.alt.api.rest.PageRestResponse.of(List.of(), 35, 10, 2)));
            final var mvc = MockMvcBuilders.webAppContextSetup(context).build();
            mvc.perform(post("/v1/events/workflow/search").contentType("application/json")
                            .content("{\"pageNo\":2,\"pageSize\":10}"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.status").value(200))
                    .andExpect(jsonPath("$.data.pageData").isArray())
                    .andExpect(jsonPath("$.data.total").value(35))
                    .andExpect(jsonPath("$.data.pageNum").value(2))
                    .andExpect(jsonPath("$.data.data").doesNotExist());
            when(service.page(eq("workflow"), any())).thenReturn(io.vavr.control.Either.left("服务不可用"));
            mvc.perform(post("/v1/events/workflow/search").contentType("application/json")
                            .content("{\"pageNo\":2,\"pageSize\":10}"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.status").value(600))
                    .andExpect(jsonPath("$.title").value("服务不可用"));
        });
    }

    @AfterEach
    void clear() {
        UserContextHolder.clear();
    }

    @ParameterizedTest
    @CsvSource({"master,1,200", "master,7,403", "t001,1,403"})
    void requiresThePlatformAdministratorIdentity(String tenant, String id, int expected) {
        runner().run(context -> {
            final var user = SecurityUser.withUsername("tester").id(id).tenant(tenant).roles().build();
            user.setActiveTenant("t002");
            UserContextHolder.set(UsernamePasswordAuthenticationToken.authenticated(user, null, List.of()));
            MockMvcBuilders.webAppContextSetup(context).build().perform(get("/v1/events/services"))
                    .andExpect(status().is(expected));
            verify(context.getBean(PlatformEventService.class), times(expected == 200 ? 1 : 0)).listServices();
        });
    }

    @Test
    void neverTreatsAnInternalServiceAsAPlatformAdministrator() {
        runner().run(context -> {
            UserContextHolder.set(new ServiceCallAuthentication("workflow", ServiceCallMode.SERVICE, Option.none(), Option.none()));
            MockMvcBuilders.webAppContextSetup(context).build().perform(get("/v1/events/services"))
                    .andExpect(status().isForbidden());
            verifyNoInteractions(context.getBean(PlatformEventService.class));
        });
    }

    private WebApplicationContextRunner runner() {
        return new WebApplicationContextRunner().withConfiguration(AutoConfigurations.of(SecurityAutoConfiguration.class))
                .withUserConfiguration(Endpoints.class).withPropertyValues("security.context.admin.tenant=master");
    }

    @Configuration(proxyBeanMethods = false)
    @EnableWebMvc
    @Import({EventManagementConfiguration.class, EventManageController.class, AdminSecurityExceptionAdvice.class})
    static class Endpoints {
        @Bean
        PlatformEventService service() {
            final var service = mock(PlatformEventService.class);
            when(service.listServices()).thenReturn(List.of(new EventServiceVO("local", "管理后台")));
            return service;
        }
    }
}
