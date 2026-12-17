package com.github.zeng.alt.admin.domain.port.query;

/**
 * 用户列表支持的筛选条件。
 *
 * @param username 用户名片段
 * @param gender 性别
 * @param deptId 部门主键
 * @param enabled 启用状态
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record UserQuery(String username, String gender, Long deptId, Boolean enabled) {
}
