package com.github.zeng.alt.admin.query.service;

import com.github.zeng.alt.admin.infrastructure.entity.DataPermissionEntity;
import com.github.zeng.alt.admin.infrastructure.entity.DataPermissionResource;
import com.github.zeng.alt.admin.infrastructure.entity.Role;
import com.github.zeng.alt.admin.infrastructure.repository.DataPermissionRepository;
import com.github.zeng.alt.admin.infrastructure.repository.DepartmentRepository;
import com.github.zeng.alt.admin.infrastructure.security.AdminAbacService;
import com.github.zeng.alt.admin.infrastructure.security.SecurityOperationCatalog;
import com.github.zeng.alt.admin.infrastructure.security.SecurityOperationKind;
import com.github.zeng.alt.admin.infrastructure.security.SecurityOperationVO;
import com.github.zeng.alt.admin.query.api.dto.DataPermissionPageQuery;
import com.github.zeng.alt.admin.query.api.dto.DataPermissionRuleCmd;
import com.github.zeng.alt.admin.query.api.dto.DataPermissionRuleVO;
import com.github.zeng.alt.admin.query.service.transformation.DataPermissionMapper;
import com.github.zeng.alt.security.api.AuthHelper;
import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.security.data.DataPermissionScope;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import io.vavr.control.Either;
import io.vavr.control.Option;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 管理当前租户内各服务的查询数据权限规则。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Service
@RequiredArgsConstructor
public class DataPermissionManagementService {
    private static final String MISSING_RULE = "数据权限规则不存在";
    private final DataPermissionRepository rules;
    private final DepartmentRepository departments;
    private final AdminAbacService users;
    private final AuthHelper auth;
    private final DataPermissionMapper mapper;
    private final SecurityOperationCatalog catalog;
    private final BusinessPermissionGrantService grants;

    public List<SecurityOperationVO> listPermissions() {
        tenant();
        return catalog.listDataOperations();
    }

    @Transactional(readOnly = true)
    public Page<DataPermissionRuleVO> page(DataPermissionPageQuery query) {
        final String tenant = tenant();
        final var pageable = PageRequest.of(query.pageNo() - 1, query.pageSize(),
                Sort.by(Sort.Direction.DESC, "dataPermissionId"));
        return rules.page(tenant, Option.of(query.serviceId()).getOrElse(""), Option.of(query.permission()).getOrElse(""),
                Option.of(query.roleCode()).getOrElse(""), pageable).map(mapper::toVO);
    }

    @Transactional(rollbackFor = Exception.class)
    public Either<String, DataPermissionRuleVO> create(DataPermissionRuleCmd command) {
        final String tenant = tenant();
        return validate(tenant, command).map(validated -> {
            final var rule = new DataPermissionEntity();
            rule.setTenantBy(tenant);
            apply(tenant, command, validated, rule);
            return mapper.toVO(rules.save(rule));
        });
    }

    @Transactional(rollbackFor = Exception.class)
    public Either<String, DataPermissionRuleVO> update(Long id, DataPermissionRuleCmd command) {
        final String tenant = tenant();
        return rules.findBusinessRule(id, tenant)
                .toEither(MISSING_RULE).flatMap(rule -> validate(tenant, command)
                        .map(validated -> {
                            apply(tenant, command, validated, rule);
                            return mapper.toVO(rule);
                        }));
    }

    @Transactional(rollbackFor = Exception.class)
    public Either<String, Boolean> delete(Long id) {
        final String tenant = tenant();
        return rules.findBusinessRule(id, tenant)
                .toEither(MISSING_RULE).peek(rules::delete).map(rule -> true);
    }

    private String tenant() {
        if (!auth.hasAdmin() || users.getAuthenticatedUser(UserContextHolder.getAuthentication()).isLeft()) {
            throw new AccessDeniedException("无权管理当前租户的数据权限");
        }
        return TenantContextHolder.getTenantId();
    }

    private void apply(String tenant, DataPermissionRuleCmd command, ValidatedRule validated, DataPermissionEntity rule) {
        rule.setPermission(validated.permission());
        mapper.merge(command, rule);
        if (rule.isEnabled()) {
            grants.grant(tenant, validated.role(), validated.permission());
        }
    }

    private Either<String, ValidatedRule> validate(String tenant, DataPermissionRuleCmd command) {
        final String service = StringUtils.hasText(command.serviceId()) ? command.serviceId() : catalog.serviceId();
        final var operation = catalog.findPermission(SecurityOperationKind.DATA, service, command.permission())
                .map(DataPermissionResource.class::cast);
        if (operation.isEmpty()) {
            return Either.left("请选择支持数据权限的查询");
        }
        final var role = grants.findEnabledRole(tenant, command.roleCode());
        if (role.isEmpty()) {
            return Either.left("请选择当前租户的有效角色");
        }
        final boolean specifyDepartments = command.scope() == DataPermissionScope.DEPT_SET;
        if (!specifyDepartments && !command.departmentIds().isEmpty()) {
            return Either.left("只有指定部门范围可以关联部门");
        }
        if (specifyDepartments && (command.departmentIds().isEmpty()
                || departments.countByTenantByAndDeptIdInAndEnabledTrue(tenant, command.departmentIds())
                != command.departmentIds().size())) {
            return Either.left("请选择当前租户的有效部门");
        }
        return Either.right(new ValidatedRule(operation.get(), role.get()));
    }

    private record ValidatedRule(DataPermissionResource permission, Role role) {
    }
}
