package com.github.zeng.alt.admin.infrastructure.tenantstore;

import com.github.zeng.alt.tenant.api.TenantConnectionDto;

/**
 * 经数据库枚举校验后的租户连接选择。
 *
 * @param source 数据源资料
 * @param databaseName 选中的数据库
 * @param runtimeKey 连接池路由键
 * @param connection 实际连接配置
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record TenantConnectionSelectionDto(
    TenantDataSourceDto source,
    String databaseName,
    String runtimeKey,
    TenantConnectionDto connection
) {
}
