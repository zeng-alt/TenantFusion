package com.github.zeng.alt.admin.domain.command.handler;

import com.github.zeng.alt.admin.domain.command.AuthorizePermissionCmd;
import com.github.zeng.alt.admin.domain.command.CreateRoleCmd;
import com.github.zeng.alt.admin.domain.command.PatchRoleCmd;
import com.github.zeng.alt.admin.domain.port.repository.RoleCommandRepository;
import com.github.zeng.alt.admin.domain.port.security.UserAccountSecurity;
import com.github.zeng.alt.api.exception.BaseException;
import com.github.zeng.alt.security.api.AuthHelper;
import io.vavr.control.Either;
import io.vavr.control.Option;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

/**
 * 维护角色及其资源权限，角色状态变化时使成员的身份快照失效。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class RoleCommandHandler {
    private final RoleCommandRepository roles;
    private final UserAccountSecurity security;
    private final AuthHelper auth;

    public void create(CreateRoleCmd command) {
        final var role = roles.create(command);
        Option.of(command.permissionIds()).filter(ids -> !ids.isEmpty())
                .forEach(ids -> roles.savePermissions(role, Set.copyOf(ids), false));
    }

    public Either<String, Long> patchRole(Long id, PatchRoleCmd command) {
        return roles.findById(id).toEither("角色不存在")
                .filterOrElse(role -> !auth.hasAdminRole(role.code()), role -> "超级管理员角色不能修改")
                .map(role -> {
                    roles.patch(id, command);
                    Option.of(command.permissionIds()).forEach(ids -> roles.savePermissions(role, Set.copyOf(ids), true));
                    if (command.enabled() != null && command.enabled() != role.enabled()) {
                        security.invalidateIdentity(roles.listMemberIds(List.of(id)));
                    }
                    return id;
                });
    }

    public void authorizePermission(AuthorizePermissionCmd command) {
        final var targets = roles.findByIds(command.roleIds());
        if (targets.stream().anyMatch(role -> auth.hasAdminRole(role.code()))) {
            throw new BaseException("超级管理员角色不能修改");
        }
        if (targets.size() != command.roleIds().size()) {
            throw new BaseException("存在不存在的角色");
        }
        Option.of(command.permissionIds()).filter(ids -> !ids.isEmpty()).map(Set::copyOf)
                .forEach(ids -> targets.forEach(role -> roles.savePermissions(role, ids, false)));
    }

    public void delete(List<Long> ids) {
        final var targets = roles.findByIds(ids);
        if (targets.isEmpty()) {
            return;
        }
        security.invalidateIdentity(roles.listMemberIds(ids));
        roles.delete(targets);
    }
}
