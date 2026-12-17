package com.github.zeng.alt.admin.infrastructure.repository;

import com.github.zeng.alt.admin.domain.command.TenantCreateCmd;
import com.github.zeng.alt.admin.domain.command.TenantUpdateCmd;
import com.github.zeng.alt.admin.domain.port.query.TenantVO;
import com.github.zeng.alt.admin.domain.port.query.TenantPageQuery;
import com.github.zeng.alt.admin.infrastructure.tenantstore.TenantConnectionSelectionDto;
import io.vavr.control.Option;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

/**
 * 直连独立租户库管理 main_tenant，不经过业务库的租户路由。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public class TenantManageRepository {
    private static final String COLUMNS = """
            t.tenant_id, t.tenant_name, t.isolation_mode, t.datasource_key, t.schema_name, t.table_suffix,
            t.is_row_isolated, t.is_enabled, t.created_date, t.last_modified_date,
            t.source_id, t.database_name, s.source_name, s.db_type
            """;
    private static final String FILTER = """
            FROM main_tenant t LEFT JOIN main_tenant_datasource s ON s.source_id=t.source_id
            WHERE COALESCE(t.is_deleted, FALSE) = FALSE
              AND (LOWER(t.tenant_id) LIKE :keyword OR LOWER(COALESCE(t.tenant_name, '')) LIKE :keyword)
              AND (:allStatuses OR t.is_enabled = :enabled) AND (:allSources OR t.source_id=:sourceId)
            """;
    private static final RowMapper<TenantVO> ROW_MAPPER = (row, number) -> new TenantVO(
            row.getString("tenant_id"),
            row.getString("tenant_name"),
            row.getString("isolation_mode"),
            row.getString("datasource_key"),
            row.getString("schema_name"),
            row.getString("table_suffix"),
            row.getObject("is_row_isolated", Boolean.class),
            row.getBoolean("is_enabled"),
            row.getObject("created_date", LocalDateTime.class),
            row.getObject("last_modified_date", LocalDateTime.class),
            row.getString("source_id"),
            row.getString("source_name"),
            row.getString("db_type"),
            row.getString("database_name")
    );
    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate named;

    public TenantManageRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        this.named = new NamedParameterJdbcTemplate(jdbc);
    }

    /** 分页读取基础资料，关键字同时匹配标识和名称。 */
    public Page<TenantVO> page(String keyword, Boolean enabled, int pageNo, int pageSize) {
        return page(new TenantPageQuery(keyword, enabled, null, pageNo, pageSize));
    }

    public Page<TenantVO> page(TenantPageQuery query) {
        final var pageable = query.toPage(Sort.unsorted());
        final Map<String, Object> parameters = Map.ofEntries(
                Map.entry("keyword", "%" + query.getKeyword().trim().toLowerCase(Locale.ROOT) + "%"),
                Map.entry("allStatuses", query.getEnabled() == null),
                Map.entry("enabled", Boolean.TRUE.equals(query.getEnabled())),
                Map.entry("allSources", query.getSourceId() == null),
                Map.entry("sourceId", query.getSourceId() == null ? "" : query.getSourceId()),
                Map.entry("limit", pageable.getPageSize()),
                Map.entry("offset", pageable.getOffset())
        );
        final long total = named.queryForObject("SELECT COUNT(*) " + FILTER, parameters, Long.class);
        final var tenants = named.query("SELECT " + COLUMNS + FILTER + """
                 ORDER BY CASE WHEN t.tenant_id = 'master' THEN 0 ELSE 1 END, t.created_date DESC, t.tenant_id
                 LIMIT :limit OFFSET :offset
                """, parameters, ROW_MAPPER);
        return new PageImpl<>(tenants, pageable, total);
    }

    /** 标识保留包括已软删除的记录。 */
    public boolean exists(String tenantId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM main_tenant WHERE tenant_id = ?", Long.class, tenantId) > 0;
    }

    public Option<TenantVO> findById(String tenantId) {
        return Option.ofOptional(jdbc.query("SELECT " + COLUMNS + """
                 FROM main_tenant t LEFT JOIN main_tenant_datasource s ON s.source_id=t.source_id
                 WHERE t.tenant_id = ? AND COALESCE(t.is_deleted, FALSE) = FALSE
                """, ROW_MAPPER, tenantId).stream().findFirst());
    }

    public TenantVO create(TenantCreateCmd command, TenantConnectionSelectionDto selection, String operator) {
        jdbc.update(
                """
                INSERT INTO main_tenant (tenant_id, tenant_name, isolation_mode, is_row_isolated,
                    datasource_key, schema_name, source_id, database_name,
                    is_enabled, is_deleted, created_by, created_date, last_modified_by, last_modified_date)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, FALSE, ?, CURRENT_TIMESTAMP, ?, CURRENT_TIMESTAMP)
                """,
                command.tenantId(),
                command.tenantName().trim(),
                command.isolationMode(),
                "ROW".equals(command.isolationMode()),
                selection.runtimeKey(),
                "SCHEMA".equals(command.isolationMode()) ? command.schemaName() : null,
                selection.source().sourceId(),
                selection.databaseName(),
                command.enabled(),
                operator,
                operator
        );
        return findById(command.tenantId()).get();
    }

    /** 检查同一连接、数据库中的既有隔离边界，避免把独立库或 Schema 重复分配。 */
    public boolean existsLocation(TenantCreateCmd command) {
        return jdbc.queryForObject("""
                SELECT COUNT(*) FROM main_tenant WHERE source_id=? AND LOWER(database_name)=LOWER(?)
                  AND COALESCE(is_deleted,FALSE)=FALSE
                  AND (isolation_mode='DATABASE' OR ?='DATABASE'
                    OR (isolation_mode='SCHEMA' AND ?='SCHEMA' AND LOWER(schema_name)=LOWER(?)))
                """, Long.class, command.sourceId(), command.databaseName(), command.isolationMode(),
                command.isolationMode(), command.schemaName()) > 0;
    }

    public TenantVO update(String tenantId, TenantUpdateCmd command, String operator) {
        jdbc.update(
                """
                UPDATE main_tenant SET tenant_name = ?, is_enabled = ?,
                    last_modified_by = ?, last_modified_date = CURRENT_TIMESTAMP
                WHERE tenant_id = ? AND COALESCE(is_deleted, FALSE) = FALSE
                """,
                command.tenantName().trim(),
                command.enabled(),
                operator,
                tenantId
        );
        return findById(tenantId).get();
    }

    public void delete(String tenantId, String operator) {
        jdbc.update(
                """
                UPDATE main_tenant SET is_deleted = TRUE, is_enabled = FALSE,
                    last_modified_by = ?, last_modified_date = CURRENT_TIMESTAMP WHERE tenant_id = ?
                """,
                operator,
                tenantId
        );
    }
}
