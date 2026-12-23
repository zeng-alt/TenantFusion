package com.github.zeng.alt.admin.infrastructure.tenantstore;

import com.github.zeng.alt.admin.domain.command.TenantCreateCmd;
import com.github.zeng.alt.tenant.api.TenantConnectionDto;
import com.github.zeng.alt.tenant.api.TenantMetadataProvider;
import com.github.zeng.alt.tenant.api.TenantRoutingRegistry;
import com.github.zeng.alt.tenant.core.TenantDialectTemplate;
import com.github.zeng.alt.tenant.h2.H2TenantDialect;
import com.github.zeng.alt.tenant.liquibase.TenantLiquibaseProperties;
import com.github.zeng.alt.tenant.liquibase.TenantLiquibaseRunner;
import java.util.Map;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * 在真实 H2 连接上初始化三种隔离方式，并选用目标数据库方言目录。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class TenantDatabaseTemplateTest {
    @Test
    void initializesActualBusinessSchemaForH2() {
        final var connection = new TenantConnectionDto("jdbc:h2:mem:full_tenant;DB_CLOSE_DELAY=-1", "sa", "", "org.h2.Driver");
        final var target = TenantJdbcHelper.getDataSource(connection);
        final var properties = new TenantLiquibaseProperties();
        properties.setChangeLog("classpath:db/changelog/db.changelog-master.yaml");
        properties.setContexts("tenant");
        properties.setParameters(Map.of("changelogDir", "pg"));
        final var runner = new TenantLiquibaseRunner(properties, mock(TenantMetadataProvider.class),
                mock(TenantRoutingRegistry.class), target, new TenantDialectTemplate(new H2TenantDialect()),
                new DefaultResourceLoader(), key -> target);
        final var beans = new StaticListableBeanFactory();
        beans.addBean("runner", runner);
        final var initializer = new TenantDatabaseTemplate(beans.getBeanProvider(TenantLiquibaseRunner.class));
        final var selection = new TenantConnectionSelectionDto(TenantStoreTestHelper.source(), "FULL_TENANT", "full_managed", connection);
        assertThat(initializer.create(new TenantCreateCmd("full_tenant", "完整租户", true,
                "primary", "FULL_TENANT", "SCHEMA", "tenant_full"), selection).isRight()).isTrue();
        final var jdbc = new JdbcTemplate(target);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM tenant_full.main_user", Long.class)).isNotNull();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM tenant_full.main_role", Long.class)).isNotNull();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM tenant_full.notification_message", Long.class)).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"ROW", "SCHEMA", "DATABASE"})
    void initializesSelectedDatabaseAndOptionalSchema(String mode) {
        final var connection = new TenantConnectionDto("jdbc:h2:mem:create_" + mode + ";DB_CLOSE_DELAY=-1", "sa", "", "org.h2.Driver");
        final var target = TenantJdbcHelper.getDataSource(connection);
        final var properties = new TenantLiquibaseProperties();
        properties.setChangeLog("classpath:tenant-create-test.xml");
        properties.setParameters(Map.of("changelogDir", "pg"));
        final var runner = new TenantLiquibaseRunner(
                properties, mock(TenantMetadataProvider.class), mock(TenantRoutingRegistry.class), target,
                new TenantDialectTemplate(new H2TenantDialect()), new DefaultResourceLoader(), key -> target
        );
        final var beans = new StaticListableBeanFactory();
        beans.addBean("runner", runner);
        final var service = new TenantDatabaseTemplate(beans.getBeanProvider(TenantLiquibaseRunner.class));
        final var command = new TenantCreateCmd("new_tenant", "租户", true, "primary", "CREATE_" + mode, mode, "tenant_new");
        final var selection = new TenantConnectionSelectionDto(
                TenantStoreTestHelper.source(),
                "CREATE_" + mode,
                "managed_test",
                connection
        );
        assertThat(service.create(command, selection).isRight()).isTrue();
        final String prefix = "SCHEMA".equals(mode) ? "tenant_new." : "";
        final var jdbc = new JdbcTemplate(target);
        assertThat(jdbc.queryForObject("SELECT tenant_name FROM " + prefix + "initialization_proof", String.class)).isEqualTo("new_tenant");
        assertThat(jdbc.queryForObject("SELECT dialect_directory FROM " + prefix + "initialization_proof", String.class)).isEqualTo("h2");
    }
}
