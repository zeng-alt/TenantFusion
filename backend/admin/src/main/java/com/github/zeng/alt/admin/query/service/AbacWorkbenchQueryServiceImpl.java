package com.github.zeng.alt.admin.query.service;

import com.github.zeng.alt.domain.base.BasePage;
import com.github.zeng.alt.admin.domain.model.AbacPermissionCatalogVO;
import com.github.zeng.alt.admin.domain.model.AbacRoleGrant;
import com.github.zeng.alt.admin.domain.model.AbacWorkbenchPolicyVO;
import com.github.zeng.alt.admin.domain.model.SecurityOperationVO;
import com.github.zeng.alt.admin.domain.port.AbacManagementAccess;
import com.github.zeng.alt.admin.domain.port.AbacRoleGrantRepository;
import com.github.zeng.alt.admin.domain.port.AbacWorkbenchRepository;
import com.github.zeng.alt.admin.query.api.AbacWorkbenchQueryService;
import com.github.zeng.alt.admin.query.api.dto.AbacPermissionCatalogQuery;
import com.github.zeng.alt.admin.query.api.dto.AbacPolicyPageQuery;
import com.github.zeng.alt.admin.query.api.dto.AbacSimulationCmd;
import com.github.zeng.alt.admin.query.api.dto.AbacSimulationVO;
import com.github.zeng.alt.api.exception.BaseException;
import com.github.zeng.alt.security.abac.method.AbacSchemaDto;
import com.github.zeng.alt.security.abac.policy.AbacPolicyDto;
import io.vavr.control.Option;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 按当前租户和所选服务读取 ABAC 配置，使用方法元数据试算表达式。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Service
@RequiredArgsConstructor
public class AbacWorkbenchQueryServiceImpl implements AbacWorkbenchQueryService {
    private final AbacWorkbenchRepository repository;
    private final AbacRoleGrantRepository roleGrants;
    private final AbacManagementAccess access;
    private final AbacWorkbenchTemplate template;

    @Override
    public List<SecurityOperationVO> listPermissions() {
        return repository.listPermissions(access.requireTenant("abac:permissions:read"));
    }

    @Override
    public Page<AbacPermissionCatalogVO> pagePermissions(AbacPermissionCatalogQuery query) {
        final String tenant = access.requireTenant("abac:permissions:read");
        final String keyword = Option.of(query.keyword()).map(String::strip)
                .map(value -> value.toLowerCase(Locale.ROOT)).getOrElse("");
        return repository.pagePermissions(tenant, Option.of(query.serviceId()).getOrElse(""), keyword,
                BasePage.toPage(query.pageNo(), query.pageSize()));
    }

    @Override
    public List<String> listPermissionServices() {
        return repository.listPermissionServices(access.requireTenant("abac:permissions:read"));
    }

    @Override
    public List<AbacPolicyDto> listPolicies(String permission) {
        final String tenant = access.requireTenant("abac:policies:read");
        access.requireLocalPermissionId(permission);
        return repository.listPolicies(tenant, permission);
    }

    @Override
    public Page<AbacWorkbenchPolicyVO> pagePolicies(AbacPolicyPageQuery query) {
        final String tenant = access.requireTenant("abac:policies:read");
        final Long permissionId = access.requirePermissionId(query.serviceId(), query.permission());
        final String keyword = Option.of(query.keyword()).map(String::strip)
                .map(value -> value.toLowerCase(Locale.ROOT).replaceFirst("^#(?=[0-9]+$)", "")).getOrElse("");
        final Sort.Direction direction = "asc".equals(query.order()) ? Sort.Direction.ASC : Sort.Direction.DESC;
        final Sort sort = Sort.by(direction, Option.of(query.sort()).getOrElse("id"));
        return repository.pagePolicies(tenant, permissionId, query.preAuth(), keyword,
                BasePage.toPage(query.pageNo(), query.pageSize(), sort));
    }

    @Override
    public AbacPolicyDto getPolicy(String serviceId, String permission, Long id) {
        final String tenant = access.requireTenant("abac:policies:read");
        final Long permissionId = access.requirePermissionId(serviceId, permission);
        return repository.findPolicy(tenant, permissionId, id)
                .getOrElseThrow(() -> new BaseException(404, "策略不存在"));
    }

    @Override
    @Transactional(readOnly = true)
    public Set<String> listRoleGrants(String permission) {
        final String tenant = access.requireRoleGrantTenant();
        final Long permissionId = access.requireLocalPermissionId(permission);
        return roleGrants.listGrants(tenant, permissionId).stream()
                .filter(AbacRoleGrant::roleEnabled)
                .map(AbacRoleGrant::roleCode)
                .collect(Collectors.toUnmodifiableSet());
    }

    @Override
    public AbacSchemaDto schema(String permission, String serviceId) {
        access.requireTenant("abac:metadata:read");
        access.requireLocalEditorService(serviceId);
        access.requireLocalPermissionId(permission);
        return template.schema(permission);
    }

    @Override
    public AbacSimulationVO simulate(AbacSimulationCmd command, String serviceId) {
        final String tenant = access.requireTenant("abac:simulate");
        access.requireLocalEditorService(serviceId);
        access.requireLocalPermissionId(command.permission());
        return template.simulate(tenant, command);
    }
}
