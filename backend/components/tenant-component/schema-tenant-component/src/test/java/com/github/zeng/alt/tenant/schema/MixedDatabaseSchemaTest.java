package com.github.zeng.alt.tenant.schema;

import com.github.zeng.alt.tenant.api.TenantDialect;
import com.github.zeng.alt.tenant.api.TenantRouting;
import com.github.zeng.alt.tenant.core.TenantDialectTemplate;
import io.vavr.control.Option;
import java.sql.Connection;
import java.sql.Statement;
import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 同一服务内连接不同数据库时按真实连接选择方言。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class MixedDatabaseSchemaTest {
    @Test
    void selectsDialectUsingTheCurrentConnectionProduct() throws Exception {
        final var dialect = mock(TenantDialect.class);
        when(dialect.schemaSwitchSql("tenant_a")).thenReturn("SET SCHEMA tenant_a");
        when(dialect.schemaResetSql()).thenReturn("SET SCHEMA PUBLIC");
        final var connection = mock(Connection.class, org.mockito.Mockito.RETURNS_DEEP_STUBS);
        when(connection.getMetaData().getDatabaseProductName()).thenReturn("H2");
        final var statement = mock(Statement.class);
        when(connection.createStatement()).thenReturn(statement);
        final var template = new TenantDialectTemplate(product -> "H2".equals(product) ? Option.of(dialect) : Option.none());
        final var customizer = new SchemaConnectionCustomizer(template);
        final var routing = new TenantRouting("a", "managed", "tenant_a", null, false);
        customizer.apply(connection, routing);
        customizer.reset(connection, routing);
        verify(statement).execute("SET SCHEMA tenant_a");
        verify(statement).execute("SET SCHEMA PUBLIC");
    }
}
