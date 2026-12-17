package com.github.zeng.alt.workflow;

import com.github.zeng.alt.tenant.api.TenantMode;
import com.github.zeng.alt.tenant.api.TenantRouting;
import com.github.zeng.alt.tenant.api.TenantRoutingRegistry;
import com.github.zeng.alt.tenant.core.TenantProperties;
import com.github.zeng.alt.tenant.row.DefaultTenantDiscriminatorPolicy;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 验证 workflow 开发环境对 master 租户启用行级隔离。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class WorkflowTenantConfigurationTest {
    @ParameterizedTest
    @CsvSource({"dev,http://127.0.0.1:8080", "prod,http://admin-application:8080"})
    void feignResolvesTheProfileAddressAndRuntimeOverrides(String profile, String expected) throws Exception {
        final var environment = new MockEnvironment();
        final var loader = new YamlPropertySourceLoader();
        loader.load(profile, new ClassPathResource("application-" + profile + ".yml"))
                .forEach(environment.getPropertySources()::addLast);
        loader.load("common", new ClassPathResource("application.yml"))
                .forEach(environment.getPropertySources()::addLast);
        assertThat(environment.getProperty("spring.profiles.active")).isNull();
        assertThat(environment.getProperty("spring.profiles.default")).isEqualTo("dev");
        final String prefix = "spring.cloud.openfeign.client.config.";
        assertThat(environment.getProperty(prefix + "tenant-admin-api.url")).isEqualTo(expected);
        assertThat(environment.getProperty(prefix + "dataPermissions.url")).isEqualTo(expected);
        environment.setProperty("ADMIN_BASE_URL", "http://admin.team.svc:8080");
        assertThat(environment.getProperty(prefix + "tenant-admin-api.url")).isEqualTo("http://admin.team.svc:8080");
        assertThat(environment.getProperty("alt.camunda.identity.admin.base-url")).isEqualTo("http://admin.team.svc:8080");
        environment.setProperty("DATA_PERMISSION_ADMIN_URL", "http://permissions.team.svc");
        assertThat(environment.getProperty(prefix + "dataPermissions.url")).isEqualTo("http://permissions.team.svc");
    }

    @Test
    void masterTenantDoesNotBypassRowIsolation() throws Exception {
        final var environment = new StandardEnvironment();
        new YamlPropertySourceLoader().load("dev", new ClassPathResource("application-dev.yml"))
                .forEach(environment.getPropertySources()::addFirst);
        final TenantProperties properties = Binder.get(environment)
                .bind("alt.tenant", Bindable.of(TenantProperties.class)).get();
        assertThat(properties.getEnabled()).isTrue();
        assertThat(properties.getMode()).isEqualTo(TenantMode.ROW);
        final var routing = mock(TenantRoutingRegistry.class);
        when(routing.resolve("master")).thenReturn(TenantRouting.of("master", TenantMode.ROW, null));

        assertThat(new DefaultTenantDiscriminatorPolicy(properties, routing).isRoot("master")).isFalse();
    }
}
