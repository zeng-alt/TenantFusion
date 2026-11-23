package com.github.zeng.alt.config.jdbc;

import com.github.zeng.alt.config.ConfigTemplate;
import com.github.zeng.alt.config.client.ConfigClientAutoConfiguration;
import com.github.zeng.alt.config.client.ConfigRemoteTemplate;
import com.github.zeng.alt.config.server.config.ServerConfigAutoConfiguration;
import com.github.zeng.alt.config.server.model.ConfigAppCmd;
import com.github.zeng.alt.config.server.model.ConfigCreateCmd;
import com.github.zeng.alt.config.server.model.ConfigPageQuery;
import com.github.zeng.alt.config.server.model.ConfigUpdateCmd;
import com.github.zeng.alt.config.server.service.ConfigManageService;
import com.github.zeng.alt.config.server.service.ConfigQueryService;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.jdbc.autoconfigure.DataSourceTransactionManagerAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import com.github.zeng.alt.config.annotation.ConfigValue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * 即时参数的数据库、类型及客户端刷新集成测试。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class ConfigWorkbenchIntegrationTest {
    @TempDir
    Path directory;

    @Test
    void upgradesLegacyInstallationToDirectSavesWithoutLosingConfiguration() {
        final var source = new DriverManagerDataSource(
            "jdbc:h2:mem:direct_save_" + UUID.randomUUID() + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1", "sa", ""
        );
        new ResourceDatabasePopulator(new ClassPathResource("db/config/install-platform-v1.sql")).execute(source);
        final var jdbc = JdbcClient.create(source);
        jdbc.sql("INSERT INTO sys_config_app (app_id, app_code) VALUES (1, 'legacy')").update();
        jdbc.sql("""
                INSERT INTO sys_config_info (app_id, data_id, content, status, created_by)
                VALUES (1, 'enabled', 'true', 'draft', 'creator'),
                       (1, 'obsolete', 'false', 'deleted', 'creator')
                """).update();
        new ResourceDatabasePopulator(
            new ClassPathResource("db/config/upgrade-workbench.sql"),
            new ClassPathResource("db/config/upgrade-categories.sql"),
            new ClassPathResource("db/config/upgrade-direct-config.sql")
        ).execute(source);
        assertThat(jdbc.sql("SELECT status FROM sys_config_info WHERE data_id = 'enabled'")
                .query(String.class).single()).isEqualTo("active");
        assertThat(jdbc.sql("SELECT status FROM sys_config_info WHERE data_id = 'obsolete'")
                .query(String.class).single()).isEqualTo("deleted");
        assertThat(jdbc.sql("SELECT content FROM sys_config_info WHERE data_id = 'enabled'")
                .query(String.class).single()).isEqualTo("true");
        assertThat(jdbc.sql("SELECT created_by FROM sys_config_info WHERE data_id = 'enabled'")
                .query(String.class).single()).isEqualTo("creator");
        assertThat(jdbc.sql("""
                SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLES
                WHERE TABLE_NAME IN ('SYS_CONFIG_HISTORY', 'SYS_CONFIG_RELEASE')
                """).query(Integer.class).single()).isZero();
        jdbc.sql("INSERT INTO sys_config_info (app_id, data_id, content) VALUES (1, 'new', 'value')").update();
        assertThat(jdbc.sql("SELECT status FROM sys_config_info WHERE data_id = 'new'")
                .query(String.class).single()).isEqualTo("active");
    }

    @Test
    void savesUpdatesAndDeletesImmediately() {
        final var remote = mock(ConfigRemoteTemplate.class);
        runner().withConfiguration(AutoConfigurations.of(ConfigClientAutoConfiguration.class))
                .withBean(ConfigRemoteTemplate.class, () -> remote)
                .withBean(ParameterConsumer.class)
                .withPropertyValues("config.client.app-code=admin", "config.client.cache-dir=" + directory)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    final var manage = context.getBean(ConfigManageService.class);
                    final var queries = context.getBean(ConfigQueryService.class);
                    final var config = context.getBean(ConfigTemplate.class);
                    final var consumer = context.getBean(ParameterConsumer.class);
                    manage.createApp(new ConfigAppCmd("admin", "内部配置", null)).get();
                    final Long id = manage.create(new ConfigCreateCmd(
                        "admin", "export.limit", null, "1000", "text", null, "导出上限", "INTEGER"
                    )).get().configId();
                    assertThat(config.opsForValue().getString("export.limit").get()).isEqualTo("1000");
                    assertThat(consumer.customLimit).isEqualTo(1000);
                    manage.update(id, new ConfigUpdateCmd("2000", null, "forged")).get();
                    assertThat(config.opsForValue().getString("export.limit").get()).isEqualTo("2000");
                    assertThat(consumer.customLimit).isEqualTo(2000);
                    assertThat(queries.page(new ConfigPageQuery("admin", null, "导出", 1, 10, null))
                            .get().records()).singleElement()
                            .satisfies(row -> assertThat(row.config().content()).isEqualTo("2000"));
                    manage.delete(id).get();
                    assertThat(config.opsForValue().getString("export.limit").isEmpty()).isTrue();
                    assertThat(consumer.customLimit).isZero();
                    assertThat(queries.page(new ConfigPageQuery("admin", null, null, 1, 10, null)).get().total()).isZero();
                    verifyNoInteractions(remote);
                });
    }

    @Test
    void validatesTypesWithoutLosingPrecisionAndReusesDeletedKeys() {
        runner().run(context -> {
            final var manage = context.getBean(ConfigManageService.class);
            manage.createApp(new ConfigAppCmd("admin", "内部配置", null)).get();
            final Long id = manage.create(new ConfigCreateCmd("admin", "empty", null, "", "text", null))
                    .get().configId();
            manage.delete(id).get();
            assertThat(manage.create(new ConfigCreateCmd("admin", "empty", null, "restored", "text", null))
                    .get().configId()).isEqualTo(id);
            assertThat(manage.create(new ConfigCreateCmd(
                "admin", "decimal", null, "12345678901234567890.123456789", "text", null, "精确小数", "DECIMAL"
            )).get().content()).isEqualTo("12345678901234567890.123456789");
            assertThat(manage.create(new ConfigCreateCmd(
                "admin", "boolean", null, "yes", "text", null, "布尔", "BOOLEAN"
            )).isLeft()).isTrue();
            assertThat(manage.create(new ConfigCreateCmd(
                "admin", "integer", null, "3.1", "text", null, "整数", "INTEGER"
            )).isLeft()).isTrue();
            assertThat(manage.create(new ConfigCreateCmd(
                "admin", "json", null, "{} trailing", "json", null, "JSON", "JSON"
            )).isLeft()).isTrue();
        });
    }

    @Test
    void upgradesExistingRowsAndRemovesLegacyTenantColumns() {
        runner().run(context -> {
            final var source = context.getBean(DataSource.class);
            final var jdbc = JdbcClient.create(source);
            jdbc.sql("ALTER TABLE sys_config_info DROP COLUMN display_name").update();
            jdbc.sql("ALTER TABLE sys_config_info DROP COLUMN value_type").update();
            jdbc.sql("CREATE TABLE sys_config_release (id BIGINT)").update();
            List.of("app", "info", "release", "client_instance").forEach(table ->
                    jdbc.sql("ALTER TABLE sys_config_" + table + " ADD COLUMN tenant_id VARCHAR(255)").update());
            jdbc.sql("INSERT INTO sys_config_app (app_id, app_code, tenant_id) VALUES (1, 'legacy', 'master')").update();
            jdbc.sql("""
                    INSERT INTO sys_config_info (app_id, data_id, content, format, tenant_id)
                    VALUES (1, 'legacy.rules', '{"limit":10}', 'json', 'master')
                    """).update();
            new ResourceDatabasePopulator(new ClassPathResource("db/config/upgrade-workbench.sql")).execute(source);
            final var config = context.getBean(ConfigManageService.class).listByAppId(1L).getFirst();
            assertThat(config.content()).isEqualTo("{\"limit\":10}");
            assertThat(config.displayName()).isEqualTo("legacy.rules");
            assertThat(config.valueType()).isEqualTo("JSON");
            assertThat(jdbc.sql("""
                    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
                    WHERE TABLE_NAME LIKE 'SYS_CONFIG_%' AND COLUMN_NAME = 'TENANT_ID'
                    """).query(Integer.class).single()).isZero();
        });
    }

    private ApplicationContextRunner runner() {
        return new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(
            DataSourceTransactionManagerAutoConfiguration.class, JdbcConfigAutoConfiguration.class,
            ServerConfigAutoConfiguration.class
        )).withBean(DataSource.class, () -> {
            final var source = new DriverManagerDataSource(
                "jdbc:h2:mem:workbench_" + UUID.randomUUID() + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1", "sa", ""
            );
            new ResourceDatabasePopulator(new ClassPathResource("db/config/schema.sql")).execute(source);
            return source;
        });
    }

    /**
     * 数据库变更后直接刷新的普通业务单例。
     *
     * @author zeng-alt
     * @since 0.0.1-SNAPSHOT
     */
    static class ParameterConsumer {
        @ConfigValue(value = "export.limit", defaultValue = "0")
        private int customLimit;
    }
}
