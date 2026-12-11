package com.github.zeng.alt.admin.query.service;

import com.github.zeng.alt.domain.base.BasePage;
import com.github.zeng.alt.admin.domain.model.SecurityOperationVO;
import com.github.zeng.alt.admin.infrastructure.entity.DataPermissionEntity;
import com.github.zeng.alt.admin.infrastructure.entity.DataPermissionResource;
import com.github.zeng.alt.admin.infrastructure.entity.Role;
import com.github.zeng.alt.admin.infrastructure.repository.DataPermissionRepository;
import com.github.zeng.alt.admin.infrastructure.repository.DepartmentRepository;
import com.github.zeng.alt.admin.infrastructure.security.BusinessPermissionGrantService;
import com.github.zeng.alt.admin.infrastructure.security.SecurityOperationCatalog;
import com.github.zeng.alt.admin.query.api.DataPermissionService;
import com.github.zeng.alt.admin.domain.model.DataPermissionCatalogQuery;
import com.github.zeng.alt.admin.domain.model.DataPermissionCatalogVO;
import com.github.zeng.alt.admin.domain.model.DataPermissionPageQuery;
import com.github.zeng.alt.admin.domain.model.DataPermissionRoleOptionsVO;
import com.github.zeng.alt.admin.query.api.dto.DataPermissionRuleCmd;
import com.github.zeng.alt.admin.query.api.dto.DataPermissionRuleVO;
import com.github.zeng.alt.admin.query.service.transformation.DataPermissionMapper;
import com.github.zeng.alt.security.data.core.DataPermissionScopeRegistry;
import io.vavr.control.Either;
import io.vavr.control.Option;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Locale;

/**
 * 管理当前租户内各服务的查询数据权限规则。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Service
@RequiredArgsConstructor
public class DataPermissionManagementService implements DataPermissionService {
    private static final String MISSING_RULE = "数据权限规则不存在";
    private final DataPermissionRepository rules;
    private final DepartmentRepository departments;
    private final DataPermissionAccessService access;
    private final DataPermissionMapper mapper;
    private final SecurityOperationCatalog catalog;
    private final BusinessPermissionGrantService grants;
    private final DataPermissionScopeRegistry scopes;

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
    public Page<DataPermissionRuleVO> page(DataPermissionPageQuery query) {
        final String tenant = access.requireTenant();
        final var pageable = BasePage.toPage(query.pageNo(), query.pageSize(),
                Sort.by(Sort.Direction.DESC, "dataPermissionId"));
        final String roleKeyword = Option.of(query.roleKeyword()).map(String::strip)
                .map(value -> value.toLowerCase(Locale.ROOT)).getOrElse("");
        return rules.page(tenant, query, roleKeyword, pageable).map(this::toVO);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Either<String, DataPermissionRuleVO> create(DataPermissionRuleCmd command) {
        final String tenant = access.requireTenant();
        return validate(tenant, command, null).map(validated -> {
            final var rule = new DataPermissionEntity();
            rule.setTenantBy(tenant);
            apply(tenant, command, validated, rule);
            final var saved = rules.save(rule);
            catalog.invalidateDataRule(tenant, saved.getPermission(), saved.getRoleCode());
            return toVO(saved);
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Either<String, DataPermissionRuleVO> update(Long id, DataPermissionRuleCmd command) {
        final String tenant = access.requireTenant();
        return rules.findBusinessRule(id, tenant)
                .toEither(MISSING_RULE).flatMap(rule -> validate(tenant, command, id)
                        .map(validated -> {
                            final DataPermissionResource previousPermission = rule.getPermission();
                            final String previousRole = rule.getRoleCode();
                            apply(tenant, command, validated, rule);
                            if (!previousPermission.getPermissionId().equals(rule.getPermission().getPermissionId())
                                    || !previousRole.equals(rule.getRoleCode())) {
                                catalog.invalidateDataRule(tenant, previousPermission, previousRole);
                            }
                            catalog.invalidateDataRule(tenant, rule.getPermission(), rule.getRoleCode());
                            return toVO(rule);
                        }));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Either<String, Boolean> delete(Long id) {
        final String tenant = access.requireTenant();
        return rules.findBusinessRule(id, tenant)
                .toEither(MISSING_RULE).peek(rule -> {
                    rules.delete(rule);
                    catalog.invalidateDataRule(tenant, rule.getPermission(), rule.getRoleCode());
                }).map(rule -> true);
    }

    private DataPermissionRuleVO toVO(DataPermissionEntity rule) {
        return mapper.toVO(rule, access.isSystemAuthorized(rule.getRoleCode()));
    }

    private void apply(String tenant, DataPermissionRuleCmd command, ValidatedRule validated, DataPermissionEntity rule) {
        rule.setPermission(validated.permission());
        mapper.merge(command, rule);
        if (rule.isEnabled()) {
            grants.grant(tenant, validated.role(), validated.permission());
        }
    }

    private Either<String, ValidatedRule> validate(String tenant, DataPermissionRuleCmd command, @Nullable Long editingId) {
        if (access.isSystemAuthorized(command.roleCode())) {
            return Either.left("该角色已由系统授权，无需配置数据权限规则");
        }
        final String service = StringUtils.hasText(command.serviceId()) ? command.serviceId() : catalog.serviceId();
        final var operation = catalog.findDataPermissionForUpdate(service, command.permission());
        if (operation.isEmpty()) {
            return Either.left("请选择支持数据权限的查询");
        }
        final var role = grants.findEnabledRole(tenant, command.roleCode());
        if (role.isEmpty()) {
            return Either.left("请选择当前租户的有效角色");
        }
        final var scope = scopes.find(command.scope());
        if (scope.isEmpty()) {
            return Either.left("请选择已注册的数据权限范围");
        }
        final boolean specifyDepartments = scope.get().requiresDepartments();
        if (!specifyDepartments && !command.departmentIds().isEmpty()) {
            return Either.left("只有指定部门范围可以关联部门");
        }
        if (specifyDepartments && (command.departmentIds().isEmpty()
                || departments.countByTenantByAndDeptIdInAndEnabledTrue(tenant, command.departmentIds())
                != command.departmentIds().size())) {
            return Either.left("请选择当前租户的有效部门");
        }
        if (rules.existsOtherRule(tenant, operation.get().getPermissionId(), command.roleCode(), editingId)) {
            return Either.left("该角色在此查询权限下已配置规则");
        }
        return Either.right(new ValidatedRule(operation.get(), role.get()));
    }

    private record ValidatedRule(DataPermissionResource permission, Role role) {
    }
}
