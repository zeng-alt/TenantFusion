package com.github.zeng.alt.admin.domain.port.query;

import java.util.List;

/**
 * 数据权限工作台可配置角色及当前生效的管理员数据范围设置。
 *
 * @param roles 可配置的启用角色
 * @param administratorAll 管理员角色是否由系统授予当前租户全部数据范围
 * @param administratorCode 后端配置的管理员角色编码
 * @param administratorName 后端配置的管理员角色名称
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record DataPermissionRoleOptionsVO(
    List<RoleVO> roles,
    boolean administratorAll,
    String administratorCode,
    String administratorName
) {
    /**
     * 用于规则表单的角色选项。
     *
     * @param code 角色编码
     * @param name 角色名称
     * @author zeng-alt
     * @since 0.0.1-SNAPSHOT
     */
    public record RoleVO(
        String code,
        String name
    ) {
    }
}
