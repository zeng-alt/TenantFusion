package com.github.zeng.alt.admin.infrastructure.repository;

import com.github.zeng.alt.admin.domain.port.repository.UserRoleAssignmentRepository;
import com.github.zeng.alt.admin.infrastructure.entity.User;
import com.github.zeng.alt.admin.infrastructure.entity.UserRole;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.Set;

/**
 * 将领域层算出的角色关系变化应用到当前租户的 JPA 实体。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Repository
@RequiredArgsConstructor
public class JpaUserRoleAssignmentRepository implements UserRoleAssignmentRepository {
    private final UserRoleRepository assignments;
    private final UserRepository users;
    private final RoleRepository roles;
    private final EntityManager entities;

    @Override
    public Set<Long> listRoleIds(Long userId) {
        return assignments.listRoleIds(userId);
    }

    @Override
    public boolean hasRole(Long userId, Long roleId) {
        return assignments.existsByUserIdAndRoleId(userId, roleId);
    }

    @Override
    public boolean existsRole(Long roleId) {
        return roles.findById(roleId).isDefined();
    }

    @Override
    public boolean add(Long userId, Set<Long> roleIds) {
        final var user = entities.getReference(User.class, userId);
        final var assigned = roles.findByIdIn(roleIds);
        assigned.forEach(role -> {
            final var assignment = new UserRole();
            assignment.setUser(user);
            assignment.setRole(role);
            user.getUserRoles().add(assignment);
        });
        return !assigned.isEmpty();
    }

    @Override
    public void remove(Long userId, Set<Long> roleIds) {
        final var user = users.findById(userId);
        if (user.isEmpty()) {
            assignments.deleteByUserIdAndRoleIdIn(userId, roleIds);
            return;
        }
        // 通过 orphanRemoval 删除关系，保持 ABAC 已加载的用户角色集合与写入一致。
        user.get().getUserRoles().removeIf(assignment -> roleIds.contains(assignment.getRole().getId()));
    }
}
