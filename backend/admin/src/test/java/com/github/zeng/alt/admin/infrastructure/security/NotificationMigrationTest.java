package com.github.zeng.alt.admin.infrastructure.security;

import liquibase.integration.spring.SpringLiquibase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import javax.sql.DataSource;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 从旧站内信表升级时保留历史消息、已读状态和 JDBC 序列进度。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class NotificationMigrationTest {
    @Test
    void migratesExistingInboxAndCanRunAgain() throws Exception {
        final var source = new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1");
        verifyUpgrade(source);
    }

    @Test
    @EnabledIfSystemProperty(named = "tenant.test.pg.url", matches = ".+")
    void upgradesPostgresInboxInIsolatedSchema() throws Exception {
        final var source = new DriverManagerDataSource(
                System.getProperty("tenant.test.pg.url"),
                System.getProperty("tenant.test.pg.user", "postgres"),
                System.getProperty("tenant.test.pg.password", "")
        );
        final var jdbc = new JdbcTemplate(source);
        final String schema = "notification_" + UUID.randomUUID().toString().replace("-", "");
        jdbc.execute("CREATE SCHEMA " + schema);
        source.setSchema(schema);
        try {
            verifyUpgrade(source);
        } finally {
            jdbc.execute("DROP SCHEMA " + schema + " CASCADE");
        }
    }

    private void verifyUpgrade(DataSource source) throws Exception {
        migrate(source, "legacy/wf-inbox.sql");
        final var jdbc = new JdbcTemplate(source);
        jdbc.update("""
                INSERT INTO wf_inbox (id, tenant_by, recipient, subject, category, process_instance_id, task_id, read_at)
                VALUES (nextval('wf_inbox_id_seq'), 'master', 'alice', '审批', 'assigned', 'p1', 't1', CURRENT_TIMESTAMP)
                """);
        migrate(source, "db/changelog/notification.yaml");
        migrate(source, "db/changelog/notification.yaml");
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM notification_message WHERE id = 1 AND tenant_by = 'master'
                AND recipient = 'alice' AND reference_id = 'p1' AND dedup_key = 't1'
                AND target_path = '/my-flow/detail/p1' AND read_at IS NOT NULL
                """, Integer.class)).isOne();
        assertThat(jdbc.queryForObject("SELECT nextval('notification_message_id_seq')", Long.class)).isEqualTo(2);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM information_schema.tables
                WHERE table_schema = CURRENT_SCHEMA AND LOWER(table_name) = 'wf_inbox'
                """, Integer.class)).isZero();
    }

    private void migrate(DataSource source, String changelog) throws Exception {
        final var liquibase = new SpringLiquibase();
        liquibase.setDataSource(source);
        liquibase.setChangeLog("classpath:" + changelog);
        liquibase.afterPropertiesSet();
    }
}
