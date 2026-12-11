package com.github.zeng.alt.security.data.server;

import com.github.zeng.alt.security.data.model.DataPermissionQuery;
import com.github.zeng.alt.security.data.remote.dto.DataPermissionQueryDto;
import io.vavr.control.Either;

/**
 * 宿主业务按认证用户解析指定服务查询的有效数据范围。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@FunctionalInterface
public interface DataPermissionAuthority {
    Either<String, DataPermissionQuery> resolve(String service, DataPermissionQueryDto query);
}
