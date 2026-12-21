package com.github.zeng.alt.admin.query.service;

import com.github.zeng.alt.admin.domain.port.query.DataPermissionCatalogQuery;
import com.github.zeng.alt.admin.domain.port.query.DataPermissionCatalogVO;
import com.github.zeng.alt.admin.domain.port.query.DataPermissionPageQuery;
import com.github.zeng.alt.admin.domain.port.query.DataPermissionRoleOptionsVO;
import com.github.zeng.alt.admin.domain.port.query.SecurityOperationVO;
import com.github.zeng.alt.admin.infrastructure.entity.DataPermissionEntity;
import com.github.zeng.alt.admin.infrastructure.repository.DataPermissionRepository;
import com.github.zeng.alt.admin.infrastructure.security.DataPermissionAccessService;
import com.github.zeng.alt.admin.infrastructure.security.SecurityOperationCatalog;
import com.github.zeng.alt.admin.query.api.DataPermissionQueryService;
import com.github.zeng.alt.admin.query.api.dto.DataPermissionMatrixVO;
import com.github.zeng.alt.admin.query.api.dto.DataPermissionRuleVO;
import com.github.zeng.alt.admin.query.service.transformation.DataPermissionMapper;
import io.vavr.control.Option;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 读取当前租户的数据权限目录、角色选项和规则。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Service
@RequiredArgsConstructor
public class DataPermissionQueryServiceImpl implements DataPermissionQueryService {
    private final DataPermissionRepository rules;
    private final DataPermissionAccessService access;
    private final DataPermissionMapper mapper;
    private final SecurityOperationCatalog catalog;

    @Override
    public List<SecurityOperationVO> listPermissions() {
        access.requireTenant();
        return catalog.listDataOperations();
    }

    @Override
    public Page<DataPermissionCatalogVO> pagePermissions(DataPermissionCatalogQuery query) {
        access.requireTenant();
        return catalog.pageDataOperations(query);
    }

    @Override
    public List<String> listPermissionServices() {
        access.requireTenant();
        return catalog.listDataOperationServices();
    }

    @Override
    public DataPermissionRoleOptionsVO roleOptions() {
        return access.roleOptions();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<DataPermissionMatrixVO> pageMatrix(DataPermissionCatalogQuery query) {
        final String tenant = access.requireTenant();
        final var resources = catalog.pageDataOperations(query);
        final List<Long> permissionIds = resources.stream().map(DataPermissionCatalogVO::permissionId).toList();
        final List<DataPermissionEntity> entries = permissionIds.isEmpty()
                ? List.of() : rules.listByPermissionIds(tenant, permissionIds);
        final var effective = effectiveIds(tenant, entries);
        final var rulesByPermissionId = entries.stream().collect(Collectors.groupingBy(
                rule -> rule.getPermission().getPermissionId(),
                Collectors.toUnmodifiableMap(DataPermissionEntity::getRoleCode,
                        rule -> mapper.toCell(rule, effective.contains(rule.getDataPermissionId())))));
        return resources.map(item -> mapper.toRow(item, rulesByPermissionId.getOrDefault(item.permissionId(), Map.of())));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<DataPermissionRuleVO> page(DataPermissionPageQuery query) {
        final String tenant = access.requireTenant();
        final var pageable = query.toPage(Sort.by(Sort.Direction.DESC, "dataPermissionId"));
        final String roleKeyword = Option.of(query.getRoleKeyword()).map(String::strip)
                .map(value -> value.toLowerCase(Locale.ROOT)).getOrElse("");
        final var page = rules.page(tenant, query, roleKeyword, pageable);
        final var effective = effectiveIds(tenant, page.getContent());
        return page.map(rule -> mapper.toVO(rule, access.isSystemAuthorized(rule.getRoleCode()),
                effective.contains(rule.getDataPermissionId())));
    }

    private Set<Long> effectiveIds(String tenant, List<DataPermissionEntity> entries) {
        final var ids = entries.stream().filter(rule -> Boolean.TRUE.equals(rule.getEnabled()))
                .map(DataPermissionEntity::getDataPermissionId).toList();
        return ids.isEmpty() ? Set.of() : rules.listEffectiveRuleIds(tenant, ids);
    }
}
