package com.github.zeng.alt.admin.infrastructure.security;

import liquibase.change.core.RawSQLChange;
import liquibase.changelog.ChangeLogParameters;
import liquibase.parser.core.yaml.YamlChangeLogParser;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.jdbc.datasource.init.ScriptUtils;

import java.nio.charset.StandardCharsets;
import java.sql.DriverManager;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 执行真实升级链，验证方法规则保留、HTTP 规则退役以及已删除列不再出现在最终表结构中。
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class AbacMigrationTest {
    @Test
    void keepsOnlyActiveGrantsWhenRemovingTheSoftDeleteColumn() throws Exception {
        try (final var connection = DriverManager.getConnection("jdbc:h2:mem:role_permission_migration")) {
            final var jdbc = new JdbcTemplate(new SingleConnectionDataSource(connection, true));
            jdbc.execute("""
                    CREATE TABLE main_role_permission (role_permission_id BIGINT PRIMARY KEY, role_id BIGINT,
                        permission_id BIGINT, is_deleted BOOLEAN, UNIQUE (role_id, permission_id))
                    """);
            jdbc.update("INSERT INTO main_role_permission VALUES (1, 10, 20, FALSE), (2, 10, 21, TRUE), (3, 10, 22, NULL)");

            ScriptUtils.executeSqlScript(connection,
                    new ClassPathResource("db/changelog/shared/V0033-2026-12-18-role-permission-hard-delete.sql"));

            assertThat(jdbc.queryForList("SELECT role_permission_id FROM main_role_permission", Long.class))
                    .containsExactly(1L);
            assertThat(jdbc.update("INSERT INTO main_role_permission VALUES (4, 10, 21)")).isOne();
        }
    }

    @Test
    void splitRoutesInheritTheMenuStatusAndGrantsFromTheirOriginalTenantPermissions() throws Exception {
        try (final var connection = DriverManager.getConnection("jdbc:h2:mem:abac_route_migration;MODE=PostgreSQL");
                final var resources = new ClassLoaderResourceAccessor()) {
            final var jdbc = new JdbcTemplate(new SingleConnectionDataSource(connection, true));
            jdbc.execute("""
                    CREATE TABLE main_permission (permission_id BIGINT PRIMARY KEY, resource_type VARCHAR(16),
                    code VARCHAR(100), name VARCHAR(100), method VARCHAR(16), path VARCHAR(100), menu_id BIGINT,
                    is_enabled BOOLEAN, is_deleted BOOLEAN, tenant_by VARCHAR(50), service_id VARCHAR(100),
                    created_by VARCHAR(100), created_date TIMESTAMP)
                    """);
            jdbc.execute("""
                    CREATE TABLE main_role_permission (role_permission_id BIGINT PRIMARY KEY, role_id BIGINT,
                    permission_id BIGINT, tenant_by VARCHAR(50), is_deleted BOOLEAN,
                    created_by VARCHAR(100), created_date TIMESTAMP, UNIQUE (role_id, permission_id))
                    """);
            jdbc.update("""
                    INSERT INTO main_permission (permission_id, resource_type, code, method, menu_id,
                    is_enabled, is_deleted, tenant_by, service_id) VALUES
                    (1, 'HTTP', 'abac:permissions:read', 'GET', 10, TRUE, FALSE, 't001', ''),
                    (2, 'HTTP', 'abac:policies:read', 'GET', 10, FALSE, FALSE, 't001', ''),
                    (3, 'HTTP', 'abac:policies:update', 'PUT', 10, TRUE, FALSE, 't001', ''),
                    (4, 'HTTP', 'abac:permissions:read', 'GET', 20, TRUE, FALSE, 't002', '')
                    """);
            jdbc.update("""
                    INSERT INTO main_role_permission (role_permission_id, role_id, permission_id, tenant_by, is_deleted)
                    VALUES (1, 100, 1, 't001', FALSE), (2, 100, 2, 't001', FALSE), (3, 101, 3, 't001', TRUE),
                    (4, 102, 3, 't001', FALSE), (5, 200, 4, 't002', FALSE)
                    """);

            final var parameters = new ChangeLogParameters();
            parameters.set("changelogDir", "h2");
            final var changelog = new YamlChangeLogParser()
                    .parse("db/changelog/db.changelog-master.yaml", parameters, resources);
            final var migration = changelog.getChangeSets().stream()
                    .filter(change -> change.getId().equals("abac-workbench-route-permissions-2026-12-14"))
                    .findFirst().orElseThrow();
            final String sql = ((RawSQLChange) migration.getChanges().get(0)).getSql();
            ScriptUtils.executeSqlScript(connection, new ByteArrayResource(sql.getBytes(StandardCharsets.UTF_8)));

            assertThat(jdbc.queryForList("""
                    SELECT path FROM main_permission
                    WHERE permission_id > 4 AND tenant_by = 't001' AND menu_id = 10
                      AND method = 'GET' AND is_enabled = FALSE
                    """, String.class)).containsExactlyInAnyOrder("/v1/abac/policies/page", "/v1/abac/policies/{id}");
            assertThat(jdbc.queryForList("""
                    SELECT CONCAT(grant_row.role_id, ':', permission.code)
                    FROM main_role_permission grant_row JOIN main_permission permission
                      ON grant_row.permission_id = permission.permission_id AND grant_row.tenant_by = permission.tenant_by
                    WHERE permission.permission_id > 4
                    """, String.class)).containsExactlyInAnyOrder(
                    "100:abac:permissions:page", "100:abac:permissions:services", "100:abac:policies:page",
                    "100:abac:policies:detail", "102:abac:policies:reorder",
                    "200:abac:permissions:page", "200:abac:permissions:services");
        }
    }

    @Test
    void backfillsExecutionOrderByIdWithinEachTenantPermissionAndPhase() throws Exception {
        try (final var connection = DriverManager.getConnection("jdbc:h2:mem:abac_order_migration");
                final var statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE main_policy_rule (policy_rule_id BIGINT PRIMARY KEY, permission_id BIGINT,
                    tenant_by VARCHAR(50), is_pre_auth BOOLEAN, is_deleted BOOLEAN DEFAULT FALSE)
                    """);
            statement.execute("""
                    INSERT INTO main_policy_rule VALUES
                    (19, 1, 't001', TRUE, FALSE), (11, 1, 't001', TRUE, FALSE), (15, 1, 't001', TRUE, TRUE),
                    (12, 1, 't001', FALSE, FALSE), (13, 1, 't001', NULL, FALSE),
                    (14, 2, 't001', TRUE, FALSE), (16, 1, 't002', TRUE, FALSE)
                    """);
            ScriptUtils.executeSqlScript(connection,
                    new ClassPathResource("db/changelog/shared/V0030-2026-12-11-abac-policy-order.sql"));
            final Map<Long, Integer> positions = new LinkedHashMap<>();
            try (final var rows = statement.executeQuery("SELECT policy_rule_id, execution_order FROM main_policy_rule")) {
                while (rows.next()) {
                    positions.put(rows.getLong(1), rows.getObject(2, Integer.class));
                }
            }
            assertThat(positions).containsAllEntriesOf(Map.of(11L, 1, 19L, 2, 12L, 1, 13L, 2, 14L, 1, 16L, 1))
                    .containsEntry(15L, null);
        }
    }

    @Test
    void upgradesToMethodOnlyPoliciesAndRetainsTenantBoundManagementPermissions() throws Exception {
        try (final var connection = DriverManager.getConnection("jdbc:h2:mem:abac_migration;MODE=PostgreSQL");
                final var statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE main_permission (permission_id BIGINT PRIMARY KEY, resource_type VARCHAR(16),
                    code VARCHAR(100), name VARCHAR(100), method VARCHAR(16), path VARCHAR(100), menu_id BIGINT,
                    tenant_by VARCHAR(50), is_enabled BOOLEAN, is_deleted BOOLEAN, created_by VARCHAR(100), created_date TIMESTAMP)
                    """);
            statement.execute("""
                    CREATE TABLE main_policy_rule (policy_rule_id BIGINT PRIMARY KEY, permission_id BIGINT,
                    condition VARCHAR(1000), resource_id BIGINT, is_deleted BOOLEAN DEFAULT FALSE)
                    """);
            statement.execute("""
                    INSERT INTO main_permission (permission_id, resource_type, code, method, path, tenant_by) VALUES
                    (1, 'HTTP', 'PATCH:/v1/user/{id:\\d+}', 'PATCH', '/v1/user/{id:\\d+}', 't001'),
                    (2, 'HTTP', 'GET:/v1/user/info', 'GET', '/v1/user/info', 't002'),
                    (3, 'HTTP', 'log:read', 'GET', '/v1/log/oper/list', 't001')
                    """);
            statement.execute("""
                    INSERT INTO main_policy_rule (policy_rule_id, permission_id, condition) VALUES
                    (1, 1, 'subject[''id''] == resource[''id'']'),
                    (2, 2, 'environment[''hour''] < 24'), (3, 3, 'false')
                    """);
            ScriptUtils.executeSqlScript(connection,
                    new ClassPathResource("db/changelog/h2/V0026-2026-11-20-abac-execution-scope.sql"));
            ScriptUtils.executeSqlScript(connection,
                    new ClassPathResource("db/changelog/h2/V0027-2026-11-20-abac-method-only.sql"));
            try (final var rows = statement.executeQuery("SELECT condition, is_deleted FROM main_policy_rule ORDER BY policy_rule_id")) {
                assertThat(rows.next()).isTrue();
                assertThat(rows.getString(1)).isEqualTo("principal['id'] == resource['id']");
                assertThat(rows.getBoolean(2)).isFalse();
                assertThat(rows.next()).isTrue();
                assertThat(rows.getString(1)).isEqualTo("env['hour'] < 24");
                assertThat(rows.getBoolean(2)).isFalse();
                assertThat(rows.next()).isTrue();
                assertThat(rows.getBoolean(2)).isTrue();
            }
            try (final var rows = statement.executeQuery("""
                    SELECT tenant_by, COUNT(*) FROM main_permission WHERE code LIKE 'abac:%' GROUP BY tenant_by
                    """)) {
                int tenants = 0;
                while (rows.next()) { assertThat(rows.getInt(2)).isEqualTo(8); tenants++; }
                assertThat(tenants).isEqualTo(2);
            }
            assertThatThrownBy(() -> statement.executeQuery("SELECT execution_scope FROM main_policy_rule"))
                    .isInstanceOf(java.sql.SQLException.class);
            assertThatThrownBy(() -> statement.executeQuery("SELECT resource_id FROM main_policy_rule"))
                    .isInstanceOf(java.sql.SQLException.class);
        }
    }
}
