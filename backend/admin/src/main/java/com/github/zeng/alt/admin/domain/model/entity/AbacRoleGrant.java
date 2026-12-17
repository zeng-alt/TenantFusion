package com.github.zeng.alt.admin.domain.model.entity;

/**
 * ABAC 方法与角色之间已有的授权关系。
 *
 * @param id 授权关系标识
 * @param roleId 角色标识
 * @param roleCode 角色编码
 * @param roleEnabled 角色是否启用
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record AbacRoleGrant(Long id, Long roleId, String roleCode, boolean roleEnabled) {
}
