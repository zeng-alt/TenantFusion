package com.github.zeng.alt.admin.infrastructure.security;

import com.github.zeng.alt.admin.domain.model.value.AbacRole;
import com.github.zeng.alt.admin.domain.model.entity.AbacRoleGrant;
import com.github.zeng.alt.admin.infrastructure.entity.Role;
import com.github.zeng.alt.admin.infrastructure.entity.RolePermission;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/**
 * 将 JPA 角色与授权关系映射为授权领域所需的状态。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Mapper(componentModel = "spring")
public interface AbacRoleGrantMapper {
    @Mapping(target = "id", source = "rolePermissionId")
    @Mapping(target = "roleId", source = "role.roleId")
    @Mapping(target = "roleCode", source = "role.code")
    @Mapping(target = "roleEnabled", source = "role.enabled")
    AbacRoleGrant toGrant(RolePermission entity);

    @Mapping(target = "id", source = "roleId")
    AbacRole toRole(Role entity);
}
