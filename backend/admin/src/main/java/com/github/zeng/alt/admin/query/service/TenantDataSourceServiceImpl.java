package com.github.zeng.alt.admin.query.service;

import com.github.zeng.alt.admin.infrastructure.repository.TenantDataSourceRepository;
import com.github.zeng.alt.admin.infrastructure.tenantstore.PlatformTenantHelper;
import com.github.zeng.alt.admin.infrastructure.tenantstore.TenantConnectionTemplate;
import com.github.zeng.alt.admin.infrastructure.tenantstore.TenantCredentialTemplate;
import com.github.zeng.alt.admin.infrastructure.tenantstore.TenantDataSourceDto;
import com.github.zeng.alt.admin.infrastructure.tenantstore.TenantJdbcHelper;
import com.github.zeng.alt.admin.query.api.TenantDataSourceService;
import com.github.zeng.alt.admin.domain.command.TenantDataSourceCmd;
import com.github.zeng.alt.admin.domain.port.query.TenantDataSourceVO;
import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.tenant.api.TenantConnectionDto;
import io.vavr.control.Either;
import io.vavr.control.Option;
import io.vavr.control.Try;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 维护数据源目录，连接配置已被引用时只允许重命名。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Service
@RequiredArgsConstructor
public class TenantDataSourceServiceImpl implements TenantDataSourceService {
    private final TenantDataSourceRepository repository;
    private final TenantCredentialTemplate credentials;
    private final TenantConnectionTemplate connections;
    private final PlatformTenantHelper authorization;

    @Override
    public List<TenantDataSourceVO> list() {
        authorization.requireAdmin();
        return repository.list().stream().map(this::toVO).toList();
    }

    @Override
    @Transactional(transactionManager = "tenantManageTransactionManager", rollbackFor = Exception.class)
    public Either<String, TenantDataSourceVO> create(TenantDataSourceCmd command) {
        authorization.requireAdmin();
        return validate(command).map(valid -> repository.create(
                UUID.randomUUID().toString().replace("-", ""),
                valid,
                credentials.encrypt(Option.of(valid.password()).getOrElse("")),
                UserContextHolder.getUsername()
        )).map(this::toVO);
    }

    @Override
    @Transactional(transactionManager = "tenantManageTransactionManager", rollbackFor = Exception.class)
    public Either<String, TenantDataSourceVO> update(String id, TenantDataSourceCmd command) {
        authorization.requireAdmin();
        return validate(command).flatMap(valid -> repository.findById(id).toEither("数据源不存在")
                .flatMap(source -> updateSource(source, valid))).map(this::toVO);
    }

    @Override
    @Transactional(transactionManager = "tenantManageTransactionManager", rollbackFor = Exception.class)
    public Either<String, String> delete(String id) {
        authorization.requireAdmin();
        return repository.findById(id).toEither("数据源不存在")
                .filterOrElse(source -> "MANAGED".equals(source.origin()), source -> "内置及配置文件数据源不能删除")
                .filterOrElse(source -> source.tenantCount() == 0, source -> "数据源仍有关联租户，不能删除")
                .peek(source -> repository.delete(id, UserContextHolder.getUsername())).map(TenantDataSourceDto::sourceId);
    }

    @Override
    public Either<String, List<String>> listDatabases(String id) {
        authorization.requireAdmin();
        return repository.findById(id).filter(TenantDataSourceDto::enabled).toEither("数据源不存在或已停用")
                .flatMap(source -> TenantJdbcHelper.listDatabases(connections.getConfig(source)));
    }

    @Override
    public Either<String, String> test(String id, TenantDataSourceCmd command) {
        authorization.requireAdmin();
        return validate(command).flatMap(valid -> {
            final Option<TenantDataSourceDto> saved = Option.of(id).flatMap(repository::findById);
            if (id != null && saved.isEmpty()) {
                return Either.left("数据源不存在");
            }
            final TenantConnectionDto config = saved.filter(source -> !"MANAGED".equals(source.origin()))
                    .map(connections::getConfig).getOrElse(() -> new TenantConnectionDto(
                            valid.jdbcUrl(), valid.username(), Option.of(valid.password()).filter(StringUtils::hasText)
                                    .getOrElse(() -> saved.map(source -> credentials.decrypt(source.passwordCipher())).getOrElse("")),
                            "PG".equals(valid.dbType()) ? "org.postgresql.Driver" : "org.h2.Driver"
                    ));
            return Try.withResources(() -> TenantJdbcHelper.getDataSource(config).getConnection())
                    .of(connection -> "连接成功 · " + connection.getMetaData().getDatabaseProductName())
                    .toEither().mapLeft(failure -> "连接失败，请检查地址、账号、密码及网络权限");
        });
    }

    private Either<String, TenantDataSourceDto> updateSource(TenantDataSourceDto source, TenantDataSourceCmd command) {
        if (!"MANAGED".equals(source.origin()) || source.tenantCount() > 0) {
            final boolean unchanged = Objects.equals(source.dbType(), command.dbType())
                    && Objects.equals(source.jdbcUrl(), command.jdbcUrl())
                    && Objects.equals(source.username(), command.username())
                    && source.enabled() == command.enabled() && !StringUtils.hasText(command.password());
            if (!unchanged) {
                return Either.left("该数据源来自配置文件或已关联租户，连接配置不可修改");
            }
            return Either.right(repository.updateName(source.sourceId(), command.sourceName(), UserContextHolder.getUsername()));
        }
        final String encrypted = Option.of(command.password()).filter(StringUtils::hasText)
                .map(credentials::encrypt).getOrElse(source.passwordCipher());
        return Either.right(repository.update(source.sourceId(), command, encrypted, UserContextHolder.getUsername()));
    }

    private Either<String, TenantDataSourceCmd> validate(TenantDataSourceCmd command) {
        final String url = command.jdbcUrl().trim();
        if ("PG".equals(command.dbType()) && !StringUtils.hasText(command.username())) {
            return Either.left("请输入 PostgreSQL 数据库账号");
        }
        if (!("PG".equals(command.dbType()) && url.startsWith("jdbc:postgresql://"))
                && !("H2".equals(command.dbType()) && url.startsWith("jdbc:h2:"))) {
            return Either.left("连接地址与所选类型不匹配，仅支持 PostgreSQL、H2");
        }
        if (java.util.regex.Pattern.compile("(?i)(?:[?;&])(?:password|pwd|user|username|init|runscript)=").matcher(url).find()) {
            return Either.left("连接地址不能内嵌账号、密码或初始化脚本，请使用独立账号密码字段");
        }
        return Try.of(() -> TenantJdbcHelper.getDatabase(url)).filter(StringUtils::hasText).toEither()
                .mapLeft(failure -> "请输入包含默认数据库的有效 JDBC 地址")
                .map(database -> new TenantDataSourceCmd(
                        command.sourceName(),
                        command.dbType(),
                        normalizeUrl(url),
                        command.username(),
                        command.password(),
                        command.enabled()
                ));
    }

    private String normalizeUrl(String url) {
        return url.startsWith("jdbc:h2:mem:") && !url.toUpperCase(java.util.Locale.ROOT).contains("DB_CLOSE_DELAY=")
                ? url + ";DB_CLOSE_DELAY=-1" : url;
    }

    private TenantDataSourceVO toVO(TenantDataSourceDto source) {
        return new TenantDataSourceVO(
                source.sourceId(),
                source.sourceName(),
                source.dbType(),
                source.jdbcUrl(),
                source.username(),
                source.passwordSet(),
                source.origin(),
                source.defaultDatabase(),
                source.enabled(),
                source.tenantCount()
        );
    }
}
