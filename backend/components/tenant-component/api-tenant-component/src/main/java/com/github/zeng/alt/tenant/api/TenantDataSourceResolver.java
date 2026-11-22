package com.github.zeng.alt.tenant.api;

import io.vavr.control.Option;

/**
 * 为现有租户连接池贡献数据库维护的连接配置。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@FunctionalInterface
public interface TenantDataSourceResolver {
    /** 按租户路由键解析连接，未管理的键交由配置文件兜底。 */
    Option<TenantConnectionDto> resolve(String key);
}
