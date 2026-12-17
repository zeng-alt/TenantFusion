package com.github.zeng.alt.admin.infrastructure.repository;

import com.github.zeng.alt.admin.domain.model.aggregate.DataPermissionRule;
import com.github.zeng.alt.admin.domain.model.value.DataPermissionRuleScope;
import com.github.zeng.alt.admin.domain.model.value.DataPermissionRuleTarget;
import com.github.zeng.alt.admin.infrastructure.entity.DataPermissionEntity;
import io.vavr.control.Option;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

/**
 * 在 DATA 领域规则与 JPA 存储状态之间映射。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Mapper(componentModel = "spring")
public interface DataPermissionRuleEntityMapper {
    @Mapping(target = "id", source = "dataPermissionId")
    @Mapping(target = "tenant", source = "tenantBy")
    @Mapping(target = "target", source = "entity")
    @Mapping(target = "scope", source = "entity")
    DataPermissionRule toRule(DataPermissionEntity entity);

    @Mapping(target = "permissionId", source = "permission.permissionId")
    @Mapping(target = "serviceId", source = "permission.serviceId")
    @Mapping(target = "resource", source = "permission.resourceCode")
    DataPermissionRuleTarget toTarget(DataPermissionEntity entity);

    @Mapping(target = "code", source = "scope")
    DataPermissionRuleScope toScope(DataPermissionEntity entity);

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "tenantBy", source = "tenant")
    @Mapping(target = "roleCode", source = "target.roleCode")
    @Mapping(target = "scope", source = "scope.code")
    @Mapping(target = "departmentIds", source = "scope.departmentIds")
    @Mapping(target = "enabled", source = "enabled")
    void merge(DataPermissionRule rule, @MappingTarget DataPermissionEntity entity);

    default Option<Long> toId(Long id) {
        return Option.of(id);
    }
}
