package com.github.zeng.alt.security.data;

import com.github.zeng.alt.security.data.model.DataPermissionQuery;
import io.vavr.control.Either;

/**
 * 数据权限门面；终结调用重新解析主体，不跨请求复用授权结果。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@FunctionalInterface
public interface DataPermissionTemplate {
    ResourceQuery resource(String resource);

    /** 解析当前用户对该资源的有效数据范围。 */
    @FunctionalInterface
    interface ResourceQuery {
        Either<String, DataPermissionQuery> get();
    }
}
