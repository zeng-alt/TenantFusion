package com.github.zeng.alt.admin.domain.command;

import jakarta.validation.constraints.NotEmpty;

import java.util.List;

/**
 * 创建租户角色。
 *
 * @param code 角色编码
 * @param name 角色名称
 * @param enabled 是否启用，默认启用
 * @param permissionIds 菜单和接口权限
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record CreateRoleCmd(
    @NotEmpty(message = "角色编码不能为空") String code,
    @NotEmpty(message = "角色名称不能为空") String name,
    Boolean enabled,
    List<Long> permissionIds
) {
    public CreateRoleCmd {
        enabled = enabled == null || enabled;
    }
}
