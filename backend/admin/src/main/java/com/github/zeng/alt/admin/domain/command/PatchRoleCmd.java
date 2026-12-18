package com.github.zeng.alt.admin.domain.command;

import java.util.List;

/**
 * 修改角色，未提交的字段保持不变。
 *
 * @param name 角色名称
 * @param enabled 是否启用
 * @param permissionIds 菜单和接口权限，空集合表示清空
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record PatchRoleCmd(
    String name,
    Boolean enabled,
    List<Long> permissionIds
) {
}
