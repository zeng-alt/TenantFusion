package com.github.zeng.alt.admin.interfaces.mapper;

import com.github.zeng.alt.admin.domain.model.aggregate.DataPermissionRule;
import com.github.zeng.alt.admin.query.api.dto.DataPermissionRuleVO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/**
 * 将已保存的 DATA 领域规则转换为原有接口响应。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Mapper(componentModel = "spring")
public interface DataPermissionRuleResponseMapper {
    @Mapping(target = "id", expression = "java(rule.id().get())")
    @Mapping(target = "permission", source = "target.resource")
    @Mapping(target = "serviceId", source = "target.serviceId")
    @Mapping(target = "roleCode", source = "target.roleCode")
    @Mapping(target = "scope", source = "scope.code")
    @Mapping(target = "departmentIds", source = "scope.departmentIds")
    @Mapping(target = "systemAuthorized", constant = "false")
    DataPermissionRuleVO toVO(DataPermissionRule rule);
}
