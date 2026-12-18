package com.github.zeng.alt.admin.query.service.transformation;

import com.github.zeng.alt.admin.domain.port.query.DataPermissionCatalogVO;
import com.github.zeng.alt.admin.infrastructure.entity.DataPermissionEntity;
import com.github.zeng.alt.admin.query.api.dto.DataPermissionMatrixVO.RuleVO;
import com.github.zeng.alt.admin.query.api.dto.DataPermissionMatrixVO;
import com.github.zeng.alt.admin.query.api.dto.DataPermissionRuleVO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.Map;

/**
 * 在查询事务内将规则及其部门集合映射为展示结果。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Mapper(componentModel = "spring")
public interface DataPermissionMapper {
    @Mapping(target = "permission", source = "rule.permission.resourceCode")
    @Mapping(target = "serviceId", source = "rule.permission.serviceId")
    @Mapping(target = "enabled", source = "effective")
    DataPermissionRuleVO toVO(DataPermissionEntity rule, boolean systemAuthorized, boolean effective);

    @Mapping(target = "enabled", source = "effective")
    RuleVO toCell(DataPermissionEntity rule, boolean effective);

    @Mapping(target = "id", source = "item.permissionId")
    @Mapping(target = "resourceName", source = "item.name")
    @Mapping(target = "rules", source = "rules")
    DataPermissionMatrixVO toRow(DataPermissionCatalogVO item, Map<String, RuleVO> rules);
}
