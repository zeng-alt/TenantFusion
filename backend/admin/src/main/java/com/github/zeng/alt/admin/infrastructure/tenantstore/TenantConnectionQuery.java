package com.github.zeng.alt.admin.infrastructure.tenantstore;

/**
 * 从运行路由键定位管理连接。
 *
 * @param sourceId 数据源标识
 * @param databaseName 数据库名
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record TenantConnectionQuery(
    String sourceId,
    String databaseName
) {
}
