package com.github.zeng.alt.admin.domain.command;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 在选定连接和数据库中创建租户。
 *
 * @param tenantId 唯一租户标识，创建后不可修改或复用
 * @param tenantName 租户名称
 * @param enabled 是否启用
 * @param sourceId 数据源标识
 * @param databaseName 数据库名
 * @param isolationMode ROW、SCHEMA 或 DATABASE
 * @param schemaName Schema 隔离的模式名，其他方式不填写
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record TenantCreateCmd(
    @NotBlank @Pattern(regexp = "[a-z][a-z0-9_-]{0,63}", message = "租户标识须以小写字母开头，限小写字母、数字、下划线和短横线")
    String tenantId,
    @NotBlank @Size(max = 255) String tenantName,
    @NotNull Boolean enabled,
    @NotBlank @Size(max = 64) String sourceId,
    @NotBlank @Size(max = 255) String databaseName,
    @NotBlank @Pattern(regexp = "ROW|SCHEMA|DATABASE") String isolationMode,
    @Pattern(regexp = "|[A-Za-z_][A-Za-z0-9_]{0,62}") String schemaName
) {
}
