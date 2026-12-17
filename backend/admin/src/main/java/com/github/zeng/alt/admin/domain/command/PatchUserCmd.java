package com.github.zeng.alt.admin.domain.command;

import io.vavr.control.Option;

import java.util.List;

/**
 * 更新指定用户提交的属性及角色集合。
 *
 * @param username 新用户名
 * @param enabled 新启用状态
 * @param deptId 新所属部门
 * @param roleIds 角色集合，未提交时保留原角色，提交空集合时撤销所有角色
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record PatchUserCmd(
    Option<String> username,
    Option<Boolean> enabled,
    Option<Long> deptId,
    Option<List<Long>> roleIds
) {
    public PatchUserCmd {
        roleIds = roleIds.map(ids -> ids.stream().toList());
    }
}
