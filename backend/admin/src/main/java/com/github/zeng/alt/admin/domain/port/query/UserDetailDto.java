package com.github.zeng.alt.admin.domain.port.query;

import io.vavr.control.Option;

import java.time.LocalDateTime;

/**
 * 用户详情的公开字段。
 *
 * @param userId 用户主键
 * @param username 用户名
 * @param nickName 昵称
 * @param avatar 头像
 * @param email 邮箱
 * @param phoneNumber 手机号
 * @param gender 性别
 * @param deptId 部门主键
 * @param enabled 启用状态
 * @param deleted 删除状态
 * @param tenantBy 所属租户
 * @param createdBy 创建人
 * @param createdDate 创建时间
 * @param lastModifiedBy 最近修改人
 * @param lastModifiedDate 最近修改时间
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record UserDetailDto(
        Long userId,
        String username,
        String nickName,
        String avatar,
        String email,
        String phoneNumber,
        String gender,
        Long deptId,
        Boolean enabled,
        Boolean deleted,
        String tenantBy,
        Option<String> createdBy,
        Option<LocalDateTime> createdDate,
        Option<String> lastModifiedBy,
        Option<LocalDateTime> lastModifiedDate
) {
}
