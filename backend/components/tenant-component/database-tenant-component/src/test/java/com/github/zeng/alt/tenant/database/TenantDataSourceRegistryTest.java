package com.github.zeng.alt.tenant.database;

import com.github.zeng.alt.tenant.api.TenantConnectionDto;
import com.github.zeng.alt.tenant.core.TenantProperties;
import io.vavr.control.Option;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 受管理连接通过公开解析接口进入现有连接池。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class TenantDataSourceRegistryTest {
    @Test
    void resolvesManagedConnectionsAndKeepsConfigurationFallback() throws Exception {
        final var properties = new TenantProperties();
        final var configured = new TenantProperties.DataSourceConfig();
        configured.setUrl("jdbc:h2:mem:configured_source;DB_CLOSE_DELAY=-1");
        configured.setUsername("sa");
        configured.setPassword("");
        properties.getDatasources().put("configured", configured);
        final var registry = new TenantDataSourceRegistry(properties, key -> "managed".equals(key)
                ? Option.of(new TenantConnectionDto("jdbc:h2:mem:managed_source;DB_CLOSE_DELAY=-1", "sa", "", "org.h2.Driver"))
                : Option.none());
        try {
            assertThat(registry.contains("managed")).isTrue();
            assertThat(registry.contains("configured")).isTrue();
            assertThat(registry.contains("missing")).isFalse();
            try (final var connection = registry.get("managed").getConnection()) {
                assertThat(connection.getMetaData().getDatabaseProductName()).isEqualTo("H2");
            }
            assertThat(registry.get("managed")).isSameAs(registry.get("managed"));
        } finally {
            registry.destroy();
        }
    }
}
