package com.github.zeng.alt.admin.domain.port.query;

import java.time.LocalDateTime;

/**
 * 平台租户管理视图。
 *
 * @param tenantId 租户标识
 * @param tenantName 租户名称
 * @param isolationMode 现有隔离预设
 * @param dataSourceKey 数据源键，不包含连接凭据
 * @param schemaName 模式名
 * @param tableSuffix 表后缀
 * @param rowIsolated 是否开启行级隔离
 * @param enabled 是否启用
 * @param createdDate 创建时间
 * @param lastModifiedDate 最后修改时间
 * @param sourceId 所属数据源
 * @param sourceName 数据源名称
 * @param dbType 数据库类型
 * @param databaseName 数据库名
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record TenantVO(
    String tenantId,
    String tenantName,
    String isolationMode,
    String dataSourceKey,
    String schemaName,
    String tableSuffix,
    Boolean rowIsolated,
    boolean enabled,
    LocalDateTime createdDate,
    LocalDateTime lastModifiedDate,
    String sourceId,
    String sourceName,
    String dbType,
    String databaseName
) {
}
