package com.github.zeng.alt.admin.domain.event;

import java.util.Set;

/**
 * 当前租户下某个 ABAC 方法权限的角色授权已变更。
 *
 * @param tenant 租户标识
 * @param permission 方法权限编码
 * @param roleCodes 变更后授权的角色编码
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record AbacRoleGrantsChangedEvent(String tenant, String permission, Set<String> roleCodes) {
    public AbacRoleGrantsChangedEvent {
        roleCodes = Set.copyOf(roleCodes);
    }
}
