package com.github.zeng.alt.admin.query.api;

import com.github.zeng.alt.admin.domain.command.TenantDataSourceCmd;
import com.github.zeng.alt.admin.domain.port.query.TenantDataSourceVO;
import io.vavr.control.Either;
import java.util.List;

/**
 * 平台维护 PG、H2 数据源及其可访问的数据库。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public interface TenantDataSourceService {
    List<TenantDataSourceVO> list();
    Either<String, TenantDataSourceVO> create(TenantDataSourceCmd command);
    Either<String, TenantDataSourceVO> update(String id, TenantDataSourceCmd command);
    Either<String, String> delete(String id);
    Either<String, List<String>> listDatabases(String id);
    Either<String, String> test(String id, TenantDataSourceCmd command);
}
