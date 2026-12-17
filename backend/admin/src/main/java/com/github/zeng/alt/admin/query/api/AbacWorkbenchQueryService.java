package com.github.zeng.alt.admin.query.api;

import com.github.zeng.alt.admin.domain.port.query.AbacPermissionCatalogVO;
import com.github.zeng.alt.admin.domain.port.query.AbacWorkbenchPolicyVO;
import com.github.zeng.alt.admin.domain.port.query.SecurityOperationVO;
import com.github.zeng.alt.admin.query.api.dto.AbacPermissionCatalogQuery;
import com.github.zeng.alt.admin.query.api.dto.AbacPolicyPageQuery;
import com.github.zeng.alt.admin.query.api.dto.AbacSimulationCmd;
import com.github.zeng.alt.admin.query.api.dto.AbacSimulationVO;
import com.github.zeng.alt.security.abac.method.AbacSchemaDto;
import com.github.zeng.alt.security.abac.policy.AbacPolicyDto;
import org.springframework.data.domain.Page;

import java.util.List;
import java.util.Set;

/**
 * 提供 ABAC 工作台的目录、策略、角色授权和试算查询。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public interface AbacWorkbenchQueryService {
    List<SecurityOperationVO> listPermissions();

    Page<AbacPermissionCatalogVO> pagePermissions(AbacPermissionCatalogQuery query);

    List<String> listPermissionServices();

    List<AbacPolicyDto> listPolicies(String permission);

    Page<AbacWorkbenchPolicyVO> pagePolicies(AbacPolicyPageQuery query);

    AbacPolicyDto getPolicy(String serviceId, String permission, Long id);

    Set<String> listRoleGrants(String permission);

    AbacSchemaDto schema(String permission, String serviceId);

    AbacSimulationVO simulate(AbacSimulationCmd command, String serviceId);
}
