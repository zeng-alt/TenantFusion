package com.github.zeng.alt.security.data.column;

import io.vavr.control.Option;

/**
 * 新增数据权限列时可用的可信身份属性。
 *
 * @param tenantId 写入实体所属的租户
 * @param userId 当前认证用户 ID
 * @param departmentId 与写入租户一致时可用的登录部门 ID
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record DataColumnFillContext(Option<String> tenantId, Option<String> userId, Option<Long> departmentId) {
}
