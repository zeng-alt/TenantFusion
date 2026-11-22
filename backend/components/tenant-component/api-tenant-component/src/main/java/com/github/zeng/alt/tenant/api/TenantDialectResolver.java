package com.github.zeng.alt.tenant.api;

import io.vavr.control.Option;

/**
 * 根据真实 JDBC 产品名贡献对应方言，支持同一服务混用数据库类型。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@FunctionalInterface
public interface TenantDialectResolver {
    Option<TenantDialect> resolve(String productName);
}
