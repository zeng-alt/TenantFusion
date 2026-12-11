package com.github.zeng.alt.security.data.remote.dto;

import com.github.zeng.alt.security.data.model.DataPermissionQuery;

/**
 * 绑定原查询的有效范围，客户端校验后执行本地查询。
 *
 * @param query 原查询键
 * @param scope 数据权限范围
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record DataPermissionScopeDto(
    DataPermissionQueryDto query,
    DataPermissionQuery scope
) {
}
