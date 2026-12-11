package com.github.zeng.alt.admin.infrastructure.tenantstore;

import com.github.zeng.alt.tenant.api.TenantConnectionDto;
import io.vavr.control.Either;
import io.vavr.control.Try;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.springframework.modulith.NamedInterface;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/**
 * PG、H2 的连接地址与数据库枚举边界。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@NamedInterface("tenantstore")
public final class TenantJdbcHelper {
    private TenantJdbcHelper() {
    }

    public static String getDatabase(String url) {
        if (url.startsWith("jdbc:postgresql://")) {
            return URI.create(url.substring(5)).getPath().substring(1);
        }
        final String location = url.split(";", 2)[0];
        return location.substring(Math.max(location.lastIndexOf('/'), location.lastIndexOf(':')) + 1);
    }

    public static TenantConnectionDto getConnection(TenantConnectionDto original, String database) {
        if (original.url().startsWith("jdbc:h2:")) {
            if (!getDatabase(original.url()).equalsIgnoreCase(database)) {
                throw new IllegalArgumentException("H2 数据源只能选择当前连接的数据库");
            }
            return original;
        }
        final URI uri = URI.create(original.url().substring(5));
        final String encoded = URLEncoder.encode(database, StandardCharsets.UTF_8).replace("+", "%20");
        final String url = "jdbc:postgresql://" + uri.getRawAuthority() + "/" + encoded
                + (uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery());
        return new TenantConnectionDto(url, original.username(), original.password(), original.driverClassName());
    }

    public static DriverManagerDataSource getDataSource(TenantConnectionDto connection) {
        final var source = new DriverManagerDataSource(connection.url(), connection.username(), connection.password());
        source.setDriverClassName(connection.driverClassName());
        return source;
    }

    public static Either<String, List<String>> listDatabases(TenantConnectionDto config) {
        return Try.withResources(() -> getDataSource(config).getConnection()).of(connection -> {
            final List<String> names = new ArrayList<>();
            if (config.url().startsWith("jdbc:postgresql:")) {
                try (final var statement = connection.createStatement(); final var rows = statement.executeQuery("""
                        SELECT datname FROM pg_database WHERE datallowconn AND NOT datistemplate
                          AND has_database_privilege(current_user, datname, 'CONNECT') ORDER BY datname
                        """)) {
                    while (rows.next()) {
                        names.add(rows.getString(1));
                    }
                }
                return List.copyOf(names);
            }
            try (final var rows = connection.getMetaData().getCatalogs()) {
                while (rows.next()) {
                    names.add(rows.getString(1));
                }
            }
            return names.isEmpty() ? List.of(getDatabase(config.url())) : List.copyOf(names);
        }).toEither().mapLeft(failure -> "读取数据库失败，请检查连接地址、账号权限及网络");
    }
}
