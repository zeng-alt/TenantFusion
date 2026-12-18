package com.github.zeng.alt.admin.domain.command.handler;

import com.github.zeng.alt.admin.domain.model.value.UserRoleChanges;
import com.github.zeng.alt.admin.domain.port.repository.UserAccountRepository;
import com.github.zeng.alt.admin.domain.port.repository.UserRoleAssignmentRepository;
import com.github.zeng.alt.admin.domain.port.security.UserAccountSecurity;
import com.github.zeng.alt.api.exception.BaseException;
import com.github.zeng.alt.security.api.AuthHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

/**
 * 处理从用户和角色两个管理入口发起的用户角色分配。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Service
@RequiredArgsConstructor
public class UserRoleCommandHandler {
    private final UserRoleAssignmentRepository roles;
    private final UserAccountRepository users;
    private final UserAccountSecurity security;
    private final AuthHelper auth;

    @Transactional(propagation = Propagation.MANDATORY)
    public void assignInitialRoles(Long userId, Set<Long> roleIds) {
        if (!roleIds.isEmpty()) {
            roles.add(userId, roleIds);
        }
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public boolean replaceRoles(Long userId, Set<Long> roleIds) {
        final var changes = UserRoleChanges.between(roles.listRoleIds(userId), roleIds);
        if (!changes.removed().isEmpty()) {
            roles.remove(userId, changes.removed());
        }
        final boolean added = !changes.added().isEmpty() && roles.add(userId, changes.added());
        return added || !changes.removed().isEmpty();
    }

    @Transactional(rollbackFor = Exception.class)
    public void addRoleUsers(Long roleId, List<Long> userIds) {
        requireAssignable(roleId, userIds);
        final Set<Long> roleIds = Set.of(roleId);
        final var added = userIds.stream().distinct()
                .filter(id -> !roles.hasRole(id, roleId) && users.findById(id).isDefined()).toList();
        added.forEach(id -> roles.add(id, roleIds));
        security.invalidateIdentity(added);
    }

    @Transactional(rollbackFor = Exception.class)
    public void removeRoleUsers(Long roleId, List<Long> userIds) {
        requireAssignable(roleId, userIds);
        final Set<Long> roleIds = Set.of(roleId);
        final var removed = userIds.stream().distinct().filter(id -> roles.hasRole(id, roleId)).toList();
        removed.forEach(id -> roles.remove(id, roleIds));
        security.invalidateIdentity(removed);
    }

    private void requireAssignable(Long roleId, List<Long> userIds) {
        if (userIds.stream().anyMatch(auth::hasSuperUser)) {
            throw new BaseException("内置超级用户不能修改");
        }
        if (!roles.existsRole(roleId)) {
            throw new BaseException("角色不存在");
        }
    }
}
