package com.github.zeng.alt.admin.infrastructure.security;

import io.vavr.control.Option;

/**
 * 授权用用户快照，不包含口令、联系方式或关联实体。
 *
 * @param id 用户标识
 * @param tenant 所属租户
 * @param deptId 所属部门，未分配时为空
 * @param enabled 是否启用
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record AbacUserDto(
    Long id,
    String tenant,
    Option<Long> deptId,
    boolean enabled
) {
}
