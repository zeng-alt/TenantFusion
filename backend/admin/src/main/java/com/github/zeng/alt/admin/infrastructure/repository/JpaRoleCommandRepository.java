package com.github.zeng.alt.admin.infrastructure.repository;

import com.github.zeng.alt.admin.domain.command.CreateRoleCmd;
import com.github.zeng.alt.admin.domain.command.PatchRoleCmd;
import com.github.zeng.alt.admin.domain.port.repository.RoleCommandRepository;
import com.github.zeng.alt.admin.infrastructure.entity.Role;
import com.github.zeng.alt.admin.infrastructure.security.RolePermissionGrantService;
import com.github.zeng.alt.security.cache.TransactionHelper;
import com.github.zeng.alt.security.rbac.serve.repository.RbacResourceService;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import io.vavr.control.Option;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Set;

/**
 * 持久化租户角色。资源编辑只影响菜单和接口，业务授权由各自的工作台维护。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Repository
@RequiredArgsConstructor
public class JpaRoleCommandRepository implements RoleCommandRepository {
    private final RoleRepository roles;
    private final RoleCommandMapper mapper;
    private final UserRoleRepository members;
    private final DataPermissionRepository rules;
    private final RolePermissionGrantService authorization;
    private final RbacResourceService rbac;
    private final EntityManager entities;

    @Override
    public Option<RoleState> findById(Long id) {
        return roles.findById(id).map(mapper::toState);
    }

    @Override
    public List<RoleState> findByIds(List<Long> ids) {
        return roles.findByIdIn(ids).stream().map(mapper::toState).toList();
    }

    @Override
    public RoleState create(CreateRoleCmd command) {
        return mapper.toState(roles.save(mapper.toEntity(command)));
    }

    @Override
    public void patch(Long id, PatchRoleCmd command) {
        mapper.merge(command, entities.getReference(Role.class, id));
    }

    @Override
    public List<Long> listMemberIds(List<Long> roleIds) {
        return members.listMemberIds(roleIds);
    }

    @Override
    public void delete(List<RoleState> targets) {
        final var tenant = TenantContextHolder.getTenantId();
        final var codes = targets.stream().map(RoleState::code).toList();
        rules.deleteByTenantByAndRoleCodeIn(tenant, Set.copyOf(codes));
        roles.deleteAllById(targets.stream().map(RoleState::id).toList());
        TransactionHelper.afterCommit(() -> rbac.removeRolePermission(codes, tenant));
    }

    @Override
    public void savePermissions(RoleState role, Set<Long> permissionIds, boolean replace) {
        authorization.saveResources(role.id(), role.code(), permissionIds, replace);
    }
}
