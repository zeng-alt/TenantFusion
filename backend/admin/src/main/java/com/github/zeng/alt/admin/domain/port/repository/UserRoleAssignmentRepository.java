package com.github.zeng.alt.admin.domain.port.repository;

import java.util.Set;

/**
 * 在当前租户内读取并写入用户的角色关系。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public interface UserRoleAssignmentRepository {
    Set<Long> listRoleIds(Long userId);

    boolean hasRole(Long userId, Long roleId);

    boolean existsRole(Long roleId);

    /** 仅为当前租户中存在的角色创建关联。 */
    boolean add(Long userId, Set<Long> roleIds);

    void remove(Long userId, Set<Long> roleIds);
}
