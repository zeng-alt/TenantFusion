package com.github.zeng.alt.admin.domain.command;

import jakarta.validation.constraints.NotEmpty;

import java.util.List;

/**
 * 向多个角色追加菜单和接口权限。
 *
 * @param roleIds 角色标识
 * @param permissionIds 追加的权限标识
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record AuthorizePermissionCmd(
    @NotEmpty(message = "角色列表不能为空") List<Long> roleIds,
    List<Long> permissionIds
) {
}
