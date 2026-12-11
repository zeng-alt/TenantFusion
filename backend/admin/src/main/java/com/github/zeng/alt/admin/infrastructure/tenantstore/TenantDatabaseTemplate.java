package com.github.zeng.alt.admin.infrastructure.tenantstore;

import com.github.zeng.alt.admin.domain.command.TenantCreateCmd;
import com.github.zeng.alt.tenant.api.TenantRouting;
import com.github.zeng.alt.tenant.liquibase.TenantLiquibaseRunner;
import io.vavr.control.Either;
import io.vavr.control.Try;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.NamedInterface;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * 复用租户迁移组件初始化选定数据库及 Schema，初始化失败时不写租户记录。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Component
@RequiredArgsConstructor
@NamedInterface("tenantstore")
public class TenantDatabaseTemplate {
    private final ObjectProvider<TenantLiquibaseRunner> migrations;

    public Either<String, TenantConnectionSelectionDto> create(
            TenantCreateCmd command, TenantConnectionSelectionDto selection
    ) {
        final var target = TenantJdbcHelper.getDataSource(selection.connection());
        final var runner = migrations.getIfAvailable();
        if (runner == null) {
            return Try.withResources(target::getConnection).of(connection -> {
                final var metadata = connection.getMetaData();
                final String selected = "SCHEMA".equals(command.isolationMode()) ? command.schemaName() : connection.getSchema();
                final String schema = metadata.storesUpperCaseIdentifiers() && selected != null
                        ? selected.toUpperCase(java.util.Locale.ROOT) : selected;
                final String table = metadata.storesUpperCaseIdentifiers() ? "MAIN_USER" : "main_user";
                try (final var tables = metadata.getTables(null, schema, table, null)) {
                    return tables.next();
                }
            }).toEither().mapLeft(failure -> "无法访问目标租户数据库")
                    .filterOrElse(Boolean::booleanValue, present -> "目标库尚未初始化，请先启用租户迁移或准备业务表结构")
                    .map(present -> selection);
        }
        return Try.run(() -> runner.migrate(new TenantRouting(
                command.tenantId(),
                selection.runtimeKey(),
                "SCHEMA".equals(command.isolationMode()) ? command.schemaName() : null,
                null,
                "ROW".equals(command.isolationMode())
        ), target)).toEither().mapLeft(failure -> "租户结构初始化失败，请检查数据库权限、Schema 及迁移配置")
                .map(ignored -> selection);
    }
}
