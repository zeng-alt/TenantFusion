package com.github.zeng.alt.admin.infrastructure.config;

import com.github.zeng.alt.admin.interfaces.rest.ServiceCredentialController;
import com.github.zeng.alt.feign.api.ServiceCredentialCmd;
import com.github.zeng.alt.feign.api.ServiceCredentialTemplate;
import com.github.zeng.alt.feign.security.ServiceCallSecurityAutoConfiguration;
import com.github.zeng.alt.feign.security.StorageServiceCredentialTemplate;
import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.security.core.SecurityAutoConfiguration;
import com.github.zeng.alt.security.core.web.config.WebSecurityAutoConfiguration;
import com.github.zeng.alt.storage.CacheHashOperations;
import com.github.zeng.alt.storage.StorageTemplate;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 平台凭据 HTTP 管理与统一存储集成，服务身份不能替代平台管理员。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class ServiceCredentialHttpAuthorizationTest {
    @AfterEach
    void clear() {
        UserContextHolder.clear();
        TenantContextHolder.clear();
    }

    @Test
    void platformAdministratorRegistersRotatesDisablesAndDeletesWithoutExposingStoredSecrets() {
        runner().run(context -> {
            final var mvc = mvc(context);
            final var issued = mvc.perform(post("/api/service-credentials").with(authentication(user("master", "1")))
                    .contentType(MediaType.APPLICATION_JSON).content("""
                    {"serviceId":"workflow","scopes":["config:read"],"resources":{"apps":["shop"]}}
                    """)).andExpect(status().isOk()).andExpect(jsonPath("$.status").value(200)).andReturn();
            final var mapper = context.getBean(ObjectMapper.class);
            final String credential = mapper.readTree(issued.getResponse().getContentAsString()).get("data").get("credential").asString();
            assertThat(credential).isNotBlank();
            final var listing = mvc.perform(get("/api/service-credentials").with(authentication(user("master", "1"))))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.data[0].serviceId").value("workflow")).andReturn();
            assertThat(listing.getResponse().getContentAsString()).doesNotContain(credential, "credentialHash");
            final var rotated = mvc.perform(post("/api/service-credentials/workflow/rotate")
                    .with(authentication(user("master", "1")))).andExpect(status().isOk()).andReturn();
            assertThat(mapper.readTree(rotated.getResponse().getContentAsString()).get("data").get("credential").asString())
                    .isNotEqualTo(credential);
            mvc.perform(put("/api/service-credentials/workflow").with(authentication(user("master", "1")))
                    .contentType(MediaType.APPLICATION_JSON).content("""
                    {"enabled":false,"scopes":["config:read"],"resources":{"apps":["shop"]}}
                    """)).andExpect(status().isOk()).andExpect(jsonPath("$.data.enabled").value(false));
            mvc.perform(delete("/api/service-credentials/workflow").with(authentication(user("master", "1"))))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.data").value(true));
            assertThat(context.getBean(ServiceCredentialTemplate.class).getDetail("workflow").get()).isEmpty();
        });
    }

    @ParameterizedTest
    @CsvSource({"master,7", "shop,1"})
    void ordinaryUsersAndTenantAdministratorsCannotManageCredentials(String tenant, String id) {
        runner().run(context -> mvc(context).perform(get("/api/service-credentials").with(authentication(user(tenant, id))))
                .andExpect(status().isForbidden()));
    }

    @Test
    void anonymousAndServiceOnlyCallersCannotManageCredentials() {
        runner().run(context -> {
            mvc(context).perform(get("/api/service-credentials")).andExpect(status().isUnauthorized());
            final String credential = context.getBean(ServiceCredentialTemplate.class).create(new ServiceCredentialCmd(
                    "workflow", Set.of("service-credentials:manage"), Map.of())).get().credential();
            mvc(context).perform(get("/api/service-credentials").header("X-Service-Client", "workflow")
                    .header("X-Service-Key", credential).header("X-Service-Target", "admin")
                    .header("X-Service-Mode", "SERVICE")).andExpect(status().isForbidden());
        });
    }

    @Test
    void validatesRegistrationAtTheHttpBoundary() {
        runner().run(context -> mvc(context).perform(post("/api/service-credentials").with(authentication(user("master", "1")))
                .contentType(MediaType.APPLICATION_JSON).content("""
                {"serviceId":"","scopes":[""],"resources":{}}
                """)).andExpect(status().isBadRequest()));
    }

    private WebApplicationContextRunner runner() {
        final var values = new HashMap<String, Object>();
        final var hashes = mock(CacheHashOperations.class);
        when(hashes.get(anyString(), anyString())).thenAnswer(call -> values.get(call.getArgument(1)));
        when(hashes.entries(anyString())).thenAnswer(call -> Map.copyOf(values));
        doAnswer(call -> { values.put(call.getArgument(1), call.getArgument(2)); return null; })
                .when(hashes).put(anyString(), anyString(), any());
        when(hashes.delete(anyString(), any(String[].class))).thenAnswer(call -> {
            final String[] ids = call.getArgument(1);
            return java.util.Arrays.stream(ids).filter(id -> values.remove(id) != null).count();
        });
        final var storage = mock(StorageTemplate.class); when(storage.opsForHash()).thenReturn(hashes);
        final var mapper = JsonMapper.builder().build();
        return new WebApplicationContextRunner().withConfiguration(AutoConfigurations.of(SecurityAutoConfiguration.class,
                WebSecurityAutoConfiguration.class, ServiceCallSecurityAutoConfiguration.class))
                .withUserConfiguration(Application.class).withBean(ObjectMapper.class, () -> mapper)
                .withBean(ServiceCredentialTemplate.class, () -> new StorageServiceCredentialTemplate(storage, mapper))
                .withBean(AuthenticationManager.class, () -> authenticated -> authenticated)
                .withPropertyValues("security.username-login.enabled=false", "spring.application.name=admin",
                        "security.context.admin.tenant=master");
    }

    private UsernamePasswordAuthenticationToken user(String tenant, String id) {
        return UsernamePasswordAuthenticationToken.authenticated(SecurityUser.builder().id(id).username("user")
                .tenant(tenant).build(), null, List.of());
    }

    private MockMvc mvc(WebApplicationContext context) {
        return MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Configuration(proxyBeanMethods = false)
    @EnableWebMvc
    @Import({PlatformConfigConfiguration.class, ServiceCredentialController.class})
    static class Application {
    }
}
