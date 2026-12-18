package com.github.zeng.alt.admin.domain.port.repository;

import com.github.zeng.alt.admin.domain.command.CreateRoleCmd;
import com.github.zeng.alt.admin.domain.command.PatchRoleCmd;
import io.vavr.control.Option;

import java.util.List;
import java.util.Set;

/**
 * 当前租户的角色写模型与菜单、接口授权关系。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public interface RoleCommandRepository {
    Option<RoleState> findById(Long id);

    List<RoleState> findByIds(List<Long> ids);

    RoleState create(CreateRoleCmd command);

    void patch(Long id, PatchRoleCmd command);

    List<Long> listMemberIds(List<Long> roleIds);

    void delete(List<RoleState> roles);

    void savePermissions(RoleState role, Set<Long> permissionIds, boolean replace);

    /**
     * 角色变更前的授权状态。
     *
     * @param id 角色标识
     * @param code 角色编码
     * @param enabled 是否启用
     * @author zeng-alt
     * @since 0.0.1-SNAPSHOT
     */
    record RoleState(Long id, String code, boolean enabled) {
    }
}
