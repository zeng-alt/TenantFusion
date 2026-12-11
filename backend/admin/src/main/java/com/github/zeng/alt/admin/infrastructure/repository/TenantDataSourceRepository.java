package com.github.zeng.alt.admin.infrastructure.repository;

import com.github.zeng.alt.admin.infrastructure.tenantstore.TenantConnectionQuery;
import com.github.zeng.alt.admin.infrastructure.tenantstore.TenantDataSourceDto;
import com.github.zeng.alt.admin.domain.command.TenantDataSourceCmd;
import io.vavr.control.Option;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

/**
 * 在独立租户库保存受管理连接和配置文件连接的目录。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public class TenantDataSourceRepository {
    private static final String SELECT = """
            SELECT s.*, (SELECT COUNT(*) FROM main_tenant t WHERE t.source_id = s.source_id
              AND COALESCE(t.is_deleted, FALSE) = FALSE) AS tenant_count
            FROM main_tenant_datasource s WHERE s.is_deleted = FALSE
            """;
    private static final RowMapper<TenantDataSourceDto> MAPPER = (row, number) -> new TenantDataSourceDto(
            row.getString("source_id"),
            row.getString("source_name"),
            row.getString("db_type"),
            row.getString("jdbc_url"),
            row.getString("username"),
            row.getString("password_cipher"),
            row.getBoolean("password_set"),
            row.getString("origin"),
            row.getString("config_key"),
            row.getString("default_database"),
            row.getString("revision"),
            row.getBoolean("is_enabled"),
            row.getLong("tenant_count")
    );
    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate named;

    public TenantDataSourceRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        this.named = new NamedParameterJdbcTemplate(jdbc);
    }

    public List<TenantDataSourceDto> list() {
        return jdbc.query(SELECT + " ORDER BY CASE WHEN s.origin='PRIMARY' THEN 0 ELSE 1 END, s.source_name", MAPPER);
    }

    public Option<TenantDataSourceDto> findById(String id) {
        return Option.ofOptional(jdbc.query(SELECT + " AND s.source_id = ?", MAPPER, id).stream().findFirst());
    }

    public Option<TenantConnectionQuery> findByRuntimeKey(String key) {
        return Option.ofOptional(jdbc.query("""
                SELECT source_id, database_name FROM main_tenant WHERE datasource_key = ?
                  AND is_enabled = TRUE AND COALESCE(is_deleted, FALSE) = FALSE
                  AND source_id IS NOT NULL LIMIT 1
                """, (row, number) -> new TenantConnectionQuery(
                        row.getString("source_id"), row.getString("database_name")
                ), key).stream().findFirst());
    }

    public TenantDataSourceDto create(String id, TenantDataSourceCmd command, String ciphertext, String operator) {
        named.update("""
                INSERT INTO main_tenant_datasource
                  (source_id, source_name, db_type, jdbc_url, username, password_cipher, password_set,
                   origin, default_database, revision, is_enabled, is_deleted,
                   created_by, created_date, last_modified_by, last_modified_date)
                VALUES (:id, :name, :type, :url, :username, :ciphertext, :passwordSet, 'MANAGED',
                   :database, :revision, :enabled, FALSE, :operator, CURRENT_TIMESTAMP, :operator, CURRENT_TIMESTAMP)
                """, parameters(id, command, ciphertext, operator));
        return findById(id).get();
    }

    public TenantDataSourceDto update(String id, TenantDataSourceCmd command, String ciphertext, String operator) {
        named.update("""
                UPDATE main_tenant_datasource SET source_name=:name, db_type=:type, jdbc_url=:url,
                  username=:username, password_cipher=:ciphertext, password_set=:passwordSet,
                  default_database=:database, revision=:revision, is_enabled=:enabled,
                  last_modified_by=:operator, last_modified_date=CURRENT_TIMESTAMP
                WHERE source_id=:id AND is_deleted=FALSE
                """, parameters(id, command, ciphertext, operator));
        return findById(id).get();
    }

    public void delete(String id, String operator) {
        jdbc.update("""
                UPDATE main_tenant_datasource SET is_deleted=TRUE, is_enabled=FALSE,
                  last_modified_by=?, last_modified_date=CURRENT_TIMESTAMP WHERE source_id=?
                """, operator, id);
    }

    public TenantDataSourceDto updateName(String id, String name, String operator) {
        jdbc.update("""
                UPDATE main_tenant_datasource SET source_name=?, last_modified_by=?,
                  last_modified_date=CURRENT_TIMESTAMP WHERE source_id=? AND is_deleted=FALSE
                """, name.trim(), operator, id);
        return findById(id).get();
    }

    /** 配置文件仅同步连接目录，原始密码仍由原配置持有。 */
    public void saveBuiltin(TenantDataSourceDto source) {
        final var parameters = new MapSqlParameterSource()
                .addValue("id", source.sourceId()).addValue("name", source.sourceName())
                .addValue("type", source.dbType()).addValue("url", source.jdbcUrl())
                .addValue("username", source.username()).addValue("passwordSet", source.passwordSet())
                .addValue("origin", source.origin()).addValue("configKey", source.configKey())
                .addValue("database", source.defaultDatabase());
        if (findById(source.sourceId()).isEmpty()) {
            named.update("""
                    INSERT INTO main_tenant_datasource
                      (source_id, source_name, db_type, jdbc_url, username, password_set, origin, config_key,
                       default_database, revision, created_by, created_date)
                    VALUES (:id, :name, :type, :url, :username, :passwordSet, :origin, :configKey,
                       :database, 'builtin', 'system', CURRENT_TIMESTAMP)
                    """, parameters);
        }
        named.update("""
                UPDATE main_tenant_datasource SET db_type=:type, jdbc_url=:url, username=:username,
                  password_set=:passwordSet, default_database=:database WHERE source_id=:id
                """, parameters);
        named.update("""
                UPDATE main_tenant SET source_id=:id, database_name=:database WHERE source_id IS NULL
                  AND ((:origin='PRIMARY' AND datasource_key IS NULL) OR datasource_key=:configKey)
                """, parameters);
    }

    private MapSqlParameterSource parameters(String id, TenantDataSourceCmd command, String ciphertext, String operator) {
        return new MapSqlParameterSource().addValue("id", id).addValue("name", command.sourceName().trim())
                .addValue("type", command.dbType()).addValue("url", command.jdbcUrl().trim())
                .addValue("username", command.username()).addValue("ciphertext", ciphertext)
                .addValue("passwordSet", !ciphertext.isEmpty())
                .addValue("database", com.github.zeng.alt.admin.infrastructure.tenantstore.TenantJdbcHelper
                        .getDatabase(command.jdbcUrl().trim()))
                .addValue("revision", UUID.randomUUID().toString().replace("-", ""))
                .addValue("enabled", command.enabled()).addValue("operator", operator);
    }
}
