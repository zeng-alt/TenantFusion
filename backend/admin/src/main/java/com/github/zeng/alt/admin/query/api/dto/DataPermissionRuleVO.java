package com.github.zeng.alt.admin.query.api.dto;

import com.github.zeng.alt.security.data.DataPermissionScope;

import java.util.Set;

/**
 * 数据权限工作台展示的单条规则。
 *
 * @param id 规则 ID
 * @param permission 查询权限码
 * @param roleCode 授权角色编码
 * @param scope 数据范围
 * @param departmentIds 指定部门范围的部门 ID
 * @param enabled 是否生效
 * @param serviceId 权限所属服务
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record DataPermissionRuleVO(
    Long id,
    String permission,
    String roleCode,
    DataPermissionScope scope,
    Set<Long> departmentIds,
    boolean enabled,
    String serviceId
) {
}
