package com.github.zeng.alt.admin.infrastructure.projection;

/**
 * 用于计算查询范围的用户属性快照。
 *
 * @param userId 用户 ID
 * @param tenantBy 用户所属租户
 * @param deptId 用户所属部门
 * @param enabled 用户是否启用
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record UserIdentityDto(
    Long userId,
    String tenantBy,
    Long deptId,
    Boolean enabled
) {
}
