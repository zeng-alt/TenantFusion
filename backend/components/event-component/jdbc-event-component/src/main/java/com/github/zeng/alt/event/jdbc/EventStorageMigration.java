package com.github.zeng.alt.event.jdbc;

import liquibase.integration.spring.SpringLiquibase;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.core.io.ResourceLoader;

import javax.sql.DataSource;
import java.util.Map;

/**
 * 在主连接的固定 schema 执行事件迁移，不替换宿主的 SpringLiquibase Bean。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RequiredArgsConstructor
public class EventStorageMigration implements InitializingBean {
    private final DataSource dataSource;
    private final EventStoreProperties properties;
    private final ResourceLoader resources;
    private final boolean archivePublications;

    @Override
    public void afterPropertiesSet() throws Exception {
        if (!properties.isMigrationEnabled()) {
            return;
        }
        final Map<String, String> parameters;
        try (final var connection = dataSource.getConnection(); final var statement = connection.createStatement()) {
            statement.execute("CREATE SCHEMA IF NOT EXISTS " + properties.getSchema());
            parameters = Map.of(
                    "eventSchema", properties.getSchema(),
                    "outboxPrefix", properties.getTablePrefix(),
                    "legacySchema", connection.getSchema(),
                    "migrateLegacy", Boolean.toString(properties.isMigrateLegacyTables()),
                    "archivePublications", Boolean.toString(archivePublications),
                    "largeTextType", connection.getMetaData().getDatabaseProductName().equals("PostgreSQL")
                            ? "TEXT" : "CLOB"
            );
        }
        final var migration = new SpringLiquibase();
        migration.setDataSource(dataSource);
        migration.setResourceLoader(resources);
        migration.setChangeLog("classpath:db/event/changelog.yaml");
        migration.setDefaultSchema(properties.getSchema());
        migration.setLiquibaseSchema(properties.getSchema());
        migration.setChangeLogParameters(parameters);
        migration.afterPropertiesSet();
    }
}
