package com.github.zeng.alt.admin.query.service.transformation;

import com.github.zeng.alt.admin.infrastructure.entity.DataPermissionEntity;
import com.github.zeng.alt.admin.query.api.dto.DataPermissionRuleCmd;
import com.github.zeng.alt.admin.query.api.dto.DataPermissionRuleVO;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

/**
 * 在事务内读取部门集合，并将经过校验的规则表单写入实体。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Mapper(componentModel = "spring")
public interface DataPermissionMapper {
    @Mapping(target = "permission", source = "rule.permission.code")
    @Mapping(target = "serviceId", source = "rule.permission.serviceId")
    DataPermissionRuleVO toVO(DataPermissionEntity rule, boolean systemAuthorized);

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "roleCode")
    @Mapping(target = "scope")
    @Mapping(target = "departmentIds")
    @Mapping(target = "enabled")
    void merge(DataPermissionRuleCmd command, @MappingTarget DataPermissionEntity rule);
}
