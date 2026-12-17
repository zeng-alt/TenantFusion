package com.github.zeng.alt.admin.domain.model.value;

import com.github.zeng.alt.admin.domain.model.entity.AbacRoleGrant;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 将某个方法权限的角色授权替换为用户选定集合时需要应用的差异。
 *
 * @param revoked 要撤销的已存在授权
 * @param added 要新增授权的已启用角色
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record AbacRoleGrantChanges(List<AbacRoleGrant> revoked, List<AbacRole> added) {
    public AbacRoleGrantChanges {
        revoked = List.copyOf(revoked);
        added = List.copyOf(added);
    }

    /** 计算替换授权集合所需的差异。 */
    public static AbacRoleGrantChanges between(List<AbacRoleGrant> existing, List<AbacRole> enabledRoles) {
        final Set<String> desiredCodes = enabledRoles.stream().map(AbacRole::code).collect(Collectors.toSet());
        final Set<Long> existingRoleIds = existing.stream().map(AbacRoleGrant::roleId).collect(Collectors.toSet());
        final List<AbacRoleGrant> revoked = existing.stream()
                .filter(grant -> !desiredCodes.contains(grant.roleCode())).toList();
        final List<AbacRole> added = enabledRoles.stream().filter(role -> !existingRoleIds.contains(role.id())).toList();
        return new AbacRoleGrantChanges(revoked, added);
    }

    public boolean hasChanges() {
        return !revoked.isEmpty() || !added.isEmpty();
    }
}
