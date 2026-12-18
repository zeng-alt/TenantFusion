package com.github.zeng.alt.admin.infrastructure.tenantstore;

import com.github.zeng.alt.admin.domain.command.TenantCreateCmd;
import com.github.zeng.alt.admin.domain.command.TenantDataSourceCmd;
import com.github.zeng.alt.admin.infrastructure.repository.TenantDataSourceRepository;
import com.github.zeng.alt.admin.infrastructure.repository.TenantManageRepository;
import com.github.zeng.alt.admin.query.service.TenantDataSourceServiceImpl;
import com.github.zeng.alt.admin.query.service.TenantManageServiceImpl;
import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.tenant.api.TenantMetadataProvider;
import com.github.zeng.alt.tenant.api.TenantRouting;
import com.github.zeng.alt.tenant.api.TenantRoutingRegistry;
import com.github.zeng.alt.tenant.core.TenantDialectTemplate;
import com.github.zeng.alt.tenant.core.TenantProperties;
import com.github.zeng.alt.tenant.database.TenantDataSourceRegistry;
import com.github.zeng.alt.tenant.liquibase.TenantLiquibaseProperties;
import com.github.zeng.alt.tenant.liquibase.TenantLiquibaseRunner;
import com.github.zeng.alt.tenant.pg.PostgresTenantDialect;
import com.github.zeng.alt.tenant.schema.SchemaConnectionCustomizer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * 在外部提供的独立临时 PostgreSQL 中验证选库、迁移及运行连接。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@EnabledIfSystemProperty(named = "tenant.test.pg.url", matches = ".+")
class TenantDataSourcePostgresTest {
    @TempDir
    Path directory;

    @AfterEach
    void clearContext() {
        UserContextHolder.clear();
    }

    @Test
    void createsSchemaTenantUsingSelectedPostgresDatabaseAndManagedRuntimeConnection() throws Exception {
        final var user = SecurityUser.builder().id("1").username("admin").tenant("master").build();
        UserContextHolder.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(user, null, List.of()));
        final String url = System.getProperty("tenant.test.pg.url");
        final String username = System.getProperty("tenant.test.pg.user", "postgres");
        final String password = System.getProperty("tenant.test.pg.password", "test-only");
        final var metadata = new DriverManagerDataSource(url, username, password);
        new ResourceDatabasePopulator(
                new ClassPathResource("db/changelog/tenant/pg/V0001-2026-10-02-init-tenant-store.sql"),
                new ClassPathResource("db/changelog/tenant/pg/V0005-2026-11-22-tenant-datasources.sql")
        ).execute(metadata);
        final var sources = new TenantDataSourceRepository(new JdbcTemplate(metadata));
        final var credentials = new TenantCredentialTemplate(directory.resolve("key"));
        final var properties = new TenantProperties();
        final var connections = new TenantConnectionTemplate(sources, credentials, new TenantProperties.DataSourceConfig(), properties);
        final var manager = new TenantDataSourceServiceImpl(sources, credentials, connections, new PlatformTenantHelper());
        final var source = manager.create(new TenantDataSourceCmd("临时 PG", "PG", url, username, password, true)).get();
        assertThat(manager.listDatabases(source.sourceId()).get()).contains("tenant_test", "postgres");
        final var dialect = new TenantDialectTemplate(new PostgresTenantDialect());
        final var tenants = getTenantService(metadata, connections, dialect);
        final var created = tenants.create(new TenantCreateCmd(
                "pg_tenant", "PG 租户", true, source.sourceId(), "tenant_test", "SCHEMA", "tenant_pg"
        )).get();
        assertThat(created.databaseName()).isEqualTo("tenant_test");
        assertThat(created.rowIsolated()).isFalse();
        final var registry = new TenantDataSourceRegistry(properties, connections);
        final var customizer = new SchemaConnectionCustomizer(dialect);
        final var routing = new TenantRouting(created.tenantId(), created.dataSourceKey(), created.schemaName(), null, false);
        try (final var connection = registry.get(created.dataSourceKey()).getConnection()) {
            customizer.apply(connection, routing);
            try (final var statement = connection.createStatement();
                 final var rows = statement.executeQuery("SELECT dialect_directory FROM initialization_proof")) {
                assertThat(rows.next()).isTrue();
                assertThat(rows.getString(1)).isEqualTo("pg");
            }
            customizer.reset(connection, routing);
            assertThat(connection.getSchema()).isEqualTo("public");
        } finally {
            registry.destroy();
        }
    }

    private TenantManageServiceImpl getTenantService(
            DriverManagerDataSource metadata, TenantConnectionTemplate connections, TenantDialectTemplate dialect
    ) {
        final var properties = new TenantLiquibaseProperties();
        properties.setChangeLog("classpath:tenant-create-test.xml");
        properties.setParameters(Map.of("changelogDir", "h2"));
        final var runner = new TenantLiquibaseRunner(properties, mock(TenantMetadataProvider.class),
                mock(TenantRoutingRegistry.class), metadata, dialect, new DefaultResourceLoader(), key -> metadata);
        final var beans = new StaticListableBeanFactory();
        beans.addBean("runner", runner);
        return new TenantManageServiceImpl(
                new TenantManageRepository(new JdbcTemplate(metadata)),
                mock(TenantRoutingRegistry.class),
                connections,
                new TenantDatabaseTemplate(beans.getBeanProvider(TenantLiquibaseRunner.class)),
                new PlatformTenantHelper(),
                mock(ApplicationEventPublisher.class)
        );
    }
}
