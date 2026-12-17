package com.github.zeng.alt.admin.infrastructure.security;

import liquibase.Contexts;
import liquibase.LabelExpression;
import liquibase.Liquibase;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.junit.jupiter.api.Test;

import java.sql.DriverManager;
import java.util.ArrayList;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 独立执行 H2 数据权限迁移及回滚，保留原用户只读授权关联。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class DataPermissionMigrationTest {
    private static final String LEGACY_RESOURCE_RULES = """
            create table main_permission(permission_id bigint primary key, tenant_by varchar, service_id varchar,
                resource_type varchar, resource_code varchar, code varchar, is_enabled boolean, is_deleted boolean);
            create table main_role(role_id bigint, tenant_by varchar, code varchar, is_deleted boolean);
            create table main_role_permission(permission_id bigint, role_id bigint, tenant_by varchar, is_deleted boolean);
            create table main_data_permission(data_permission_id bigint primary key, tenant_by varchar,
                permission_id bigint, role_code varchar, scope_type varchar, is_enabled boolean);
            create table main_data_permission_department(data_permission_id bigint, dept_id bigint);
            insert into main_permission values
                (1,'t','admin','DATA','user','user:list',true,false),
                (2,'t','admin','DATA','user','user:detail',true,false),
                (3,'t','admin','ABAC',null,'user:list',true,false),
                (4,'t','app','DATA','user','user:list',true,false),
                (5,'other','admin','DATA','user','user:list',true,false);
            insert into main_role values (10,'t','a',false),(11,'t','b',false),(12,'t','c',false),
                (13,'t','d',false),(14,'t','e',false);
            insert into main_role_permission
                select p.permission_id, r.role_id, 't', false from main_permission p cross join main_role r
                where not (r.role_id = 14 and p.permission_id = 2);
            insert into main_data_permission values
                (11,'t',1,'a','DEPT_SET',true),(12,'t',2,'a','DEPT_SET',true),
                (21,'t',1,'b','DEPT_SET',true),(22,'t',2,'b','DEPT_SET',true),
                (31,'t',1,'c','ALL',true),(32,'t',2,'c','SELF',true),
                (42,'t',2,'d','ALL',true),
                (51,'t',1,'e','ALL',true),(52,'t',2,'e','ALL',true),
                (61,'t',4,'a','SELF',true);
            insert into main_data_permission_department values
                (11,7),(11,8),(12,8),(12,7),(21,1),(22,2);
            """;

    @Test
    void migratesOnlyConsistentScopesWithGrantsOnEveryMethod() throws Exception {
        try (final var connection = DriverManager.getConnection("jdbc:h2:mem:resource_scope");
             final var sql = connection.createStatement()) {
            sql.execute(LEGACY_RESOURCE_RULES);
            final var database = DatabaseFactory.getInstance()
                    .findCorrectDatabaseImplementation(new JdbcConnection(connection));
            try (final var liquibase = new Liquibase("db/changelog/shared/V0032-2026-12-15-data-resources.sql",
                    new ClassLoaderResourceAccessor(), database)) {
                liquibase.update(new Contexts(), new LabelExpression());
                try (final var rows = sql.executeQuery("""
                        select p.permission_id, p.code, r.role_code, r.is_enabled
                        from main_permission p left join main_data_permission r on p.permission_id = r.permission_id
                        where p.is_enabled order by p.permission_id, r.role_code
                        """)) {
                    final var scopes = new ArrayList<String>();
                    while (rows.next()) {
                        scopes.add(rows.getLong(1) + "/" + rows.getString(2) + "/" + rows.getString(3)
                                + "/" + rows.getBoolean(4));
                    }
                    assertThat(scopes).containsExactly("1/user/a/true", "1/user/b/false", "1/user/c/false",
                            "1/user/d/false", "1/user/e/false", "3/user:list/null/false", "4/user/a/true", "5/user/null/false");
                }
            }
        }
    }

    @Test
    void preservesExistingScopeAndAllowsBusinessCodesAfterUpgrade() throws Exception {
        try (final var connection = DriverManager.getConnection("jdbc:h2:mem:extensible_data_permission_scope")) {
            try (final var sql = connection.createStatement()) {
                sql.execute("""
                        create table main_data_permission (data_permission_id bigint primary key,
                          scope_type varchar(16) not null check (scope_type in ('SELF', 'DEPT', 'DEPT_TREE', 'DEPT_SET', 'ALL')))
                        """);
                sql.execute("insert into main_data_permission values (1, 'DEPT_SET')");
            }
            final var database = DatabaseFactory.getInstance()
                    .findCorrectDatabaseImplementation(new JdbcConnection(connection));
            try (final var liquibase = new Liquibase(
                    "db/changelog/shared/V0029-2026-12-10-extensible-data-permission-scope.sql",
                    new ClassLoaderResourceAccessor(), database)) {
                liquibase.update(new Contexts(), new LabelExpression());
                try (final var sql = connection.createStatement()) {
                    sql.execute("insert into main_data_permission values (2, 'REGIONAL_WAREHOUSE_ACCESS')");
                    try (final var rows = sql.executeQuery("select scope_type from main_data_permission order by data_permission_id")) {
                        assertThat(rows.next()).isTrue();
                        assertThat(rows.getString(1)).isEqualTo("DEPT_SET");
                        assertThat(rows.next()).isTrue();
                        assertThat(rows.getString(1)).isEqualTo("REGIONAL_WAREHOUSE_ACCESS");
                    }
                }
            }
        }
    }

    @Test
    void shouldMigrateAndRollbackH2WithoutChangingExistingPermissionIds() throws Exception {
        try (final var connection = DriverManager.getConnection(
                "jdbc:h2:mem:data_permission_migration;DB_CLOSE_DELAY=-1")) {
            try (final var sql = connection.createStatement()) {
                sql.execute("""
                        create table main_permission (permission_id bigint primary key, resource_type varchar(64),
                        code varchar(256), name varchar(128), method varchar(16),
                        path varchar(256), tenant_by varchar(64),
                        is_enabled boolean, is_deleted boolean)
                        """);
                sql.execute("create table main_role_permission (permission_id bigint)");
                sql.execute("""
                        insert into main_permission (permission_id, method, path)
                        values (10050, 'GET', '/v1/user/{id:old}')
                        """);
            }
            final var database = DatabaseFactory.getInstance()
                    .findCorrectDatabaseImplementation(new JdbcConnection(connection));
            try (final var liquibase = new Liquibase(
                    "db/changelog/h2/V0022-2026-11-12-data-permission.sql",
                    new ClassLoaderResourceAccessor(), database)) {
                liquibase.setChangeLogParameter("tenantName", "master");
                liquibase.update(new Contexts(), new LabelExpression());
                try (final var sql = connection.createStatement(); final var rows = sql.executeQuery(
                        "select count(*) from main_permission "
                                + "where permission_id in (10050, 20261112001, 20261112002)")) {
                    rows.next();
                    assertThat(rows.getInt(1)).isEqualTo(3);
                }
                liquibase.rollback(1, "");
                try (final var sql = connection.createStatement();
                     final var rows = sql.executeQuery("select count(*) from main_permission")) {
                    rows.next();
                    assertThat(rows.getInt(1)).isEqualTo(1);
                }
            }
        }
    }
}
