package com.github.zeng.alt.tenant.core;

import com.github.zeng.alt.tenant.api.TenantDialect;
import com.github.zeng.alt.tenant.api.TenantDialectResolver;
import com.github.zeng.alt.tenant.api.TenantRoutingException;
import io.vavr.control.Option;
import java.sql.Connection;
import java.sql.SQLException;

/**
 * 根据当前连接选择方言，固定方言构造器保留既有组件用法。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public class TenantDialectTemplate {
    private final TenantDialectResolver resolver;
    private final Option<TenantDialect> fixed;

    public TenantDialectTemplate(TenantDialectResolver resolver) {
        this.resolver = resolver;
        this.fixed = Option.none();
    }

    public TenantDialectTemplate(TenantDialect dialect) {
        this.resolver = product -> Option.none();
        this.fixed = Option.of(dialect);
    }

    public TenantDialect get(Connection connection) throws SQLException {
        if (fixed.isDefined()) {
            return fixed.get();
        }
        return resolver.resolve(connection.getMetaData().getDatabaseProductName())
                .getOrElseThrow(() -> new TenantRoutingException("当前连接没有可用的租户数据库方言"));
    }
}
