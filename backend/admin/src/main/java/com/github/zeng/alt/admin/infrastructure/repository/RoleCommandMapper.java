package com.github.zeng.alt.admin.infrastructure.repository;

import com.github.zeng.alt.admin.domain.command.CreateRoleCmd;
import com.github.zeng.alt.admin.domain.command.PatchRoleCmd;
import com.github.zeng.alt.admin.domain.port.repository.RoleCommandRepository.RoleState;
import com.github.zeng.alt.admin.infrastructure.entity.Role;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;

/**
 * 当前租户的角色写入与授权状态映射。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface RoleCommandMapper {
    Role toEntity(CreateRoleCmd command);

    RoleState toState(Role role);

    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    void merge(PatchRoleCmd command, @MappingTarget Role role);
}
