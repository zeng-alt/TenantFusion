package com.github.zeng.alt.admin.infrastructure.tenantstore;

import org.springframework.modulith.NamedInterface;
import com.github.zeng.alt.admin.infrastructure.repository.TenantDataSourceRepository;
import com.github.zeng.alt.api.exception.BaseException;
import com.github.zeng.alt.tenant.api.TenantConnectionDto;
import com.github.zeng.alt.tenant.api.TenantDataSourceResolver;
import com.github.zeng.alt.tenant.core.TenantProperties;
import io.vavr.control.Either;
import io.vavr.control.Option;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import lombok.RequiredArgsConstructor;

/**
 * 数据源目录、数据库选择和现有运行连接池之间的连接门面。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RequiredArgsConstructor
@NamedInterface("tenantstore")
public class TenantConnectionTemplate implements TenantDataSourceResolver {
    private final TenantDataSourceRepository repository;
    private final TenantCredentialTemplate credentials;
    private final TenantProperties.DataSourceConfig primary;
    private final TenantProperties properties;

    @Override
    public Option<TenantConnectionDto> resolve(String key) {
        return repository.findByRuntimeKey(key).flatMap(binding -> repository.findById(binding.sourceId())
                .filter(TenantDataSourceDto::enabled)
                .map(source -> TenantJdbcHelper.getConnection(getConfig(source), binding.databaseName())));
    }

    public Either<String, TenantConnectionSelectionDto> getSelection(String sourceId, String database) {
        return repository.findById(sourceId).filter(TenantDataSourceDto::enabled)
                .toEither("请选择有效且启用的数据源")
                .flatMap(source -> TenantJdbcHelper.listDatabases(getConfig(source))
                        .filterOrElse(names -> names.stream().anyMatch(name -> name.equals(database)),
                                names -> "所选数据库不在当前连接可访问的数据库列表中")
                        .map(names -> new TenantConnectionSelectionDto(
                                source,
                                database,
                                "managed_" + UUID.nameUUIDFromBytes((sourceId + ":" + source.revision() + ":" + database)
                                        .getBytes(StandardCharsets.UTF_8)).toString().replace("-", ""),
                                TenantJdbcHelper.getConnection(getConfig(source), database)
                        )));
    }

    public TenantConnectionDto getConfig(TenantDataSourceDto source) {
        if ("MANAGED".equals(source.origin())) {
            return new TenantConnectionDto(
                    source.jdbcUrl(),
                    source.username(),
                    credentials.decrypt(source.passwordCipher()),
                    "PG".equals(source.dbType()) ? "org.postgresql.Driver" : "org.h2.Driver"
            );
        }
        final var configured = "PRIMARY".equals(source.origin()) ? primary
                : Option.of(properties.getDatasources().get(source.configKey()))
                        .getOrElseThrow(() -> new BaseException("配置文件中的数据源已不存在"));
        return new TenantConnectionDto(
                configured.getUrl(),
                configured.getUsername(),
                configured.getPassword(),
                "PG".equals(source.dbType()) ? "org.postgresql.Driver" : "org.h2.Driver"
        );
    }
}
