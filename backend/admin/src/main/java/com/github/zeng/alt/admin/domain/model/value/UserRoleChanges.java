package com.github.zeng.alt.admin.domain.model.value;

import java.util.Set;
import java.util.stream.Collectors;

/**
 * 将用户的角色集合替换为指定集合时需要写入的差异。
 *
 * @param added 要新增的角色标识
 * @param removed 要撤销的角色标识
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record UserRoleChanges(Set<Long> added, Set<Long> removed) {
    public UserRoleChanges {
        added = Set.copyOf(added);
        removed = Set.copyOf(removed);
    }

    public static UserRoleChanges between(Set<Long> assigned, Set<Long> desired) {
        return new UserRoleChanges(desired.stream().filter(id -> !assigned.contains(id)).collect(Collectors.toSet()),
                assigned.stream().filter(id -> !desired.contains(id)).collect(Collectors.toSet()));
    }
}
