package com.github.zeng.alt.admin.domain.model.value;

/**
 * 可用于 ABAC 方法授权的租户角色。
 *
 * @param id 角色标识
 * @param code 角色编码
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record AbacRole(Long id, String code) {
}
