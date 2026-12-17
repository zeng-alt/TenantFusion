package com.github.zeng.alt.admin.domain.service;

import com.github.zeng.alt.admin.domain.command.DataPermissionRuleCmd;
import com.github.zeng.alt.admin.domain.model.value.DataPermissionRuleScope;
import com.github.zeng.alt.admin.domain.model.value.DataPermissionRuleTarget;
import com.github.zeng.alt.admin.domain.port.repository.DataPermissionRuleRepository;
import com.github.zeng.alt.admin.domain.port.security.DataPermissionRuleAccess;
import com.github.zeng.alt.admin.domain.port.security.DataPermissionRuleGrantService;
import com.github.zeng.alt.security.data.core.DataPermissionScopeRegistry;
import io.vavr.control.Either;
import io.vavr.control.Option;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 校验数据权限规则的跨聚合约束，包括角色授权、部门归属和重复规则。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Service
@RequiredArgsConstructor
public class DataPermissionRuleValidationService {
    private final DataPermissionRuleRepository rules;
    private final DataPermissionRuleAccess access;
    private final DataPermissionRuleGrantService grants;
    private final DataPermissionScopeRegistry scopes;

    /** 在命令事务内锁定权限目标，确保查重与写入使用同一边界。 */
    public Either<String, ValidatedRule> validate(String tenant, DataPermissionRuleCmd command, Option<Long> editingId) {
        if (access.isSystemAuthorized(command.roleCode())) {
            return Either.left("该角色已由系统授权，无需配置数据权限规则");
        }
        return rules.lockTarget(tenant, command.serviceId(), command.resource(), command.roleCode())
                .toEither("请选择有效的数据资源")
                .flatMap(target -> grants.findEnabledRoleId(tenant, target.roleCode())
                        .toEither("请选择当前租户的有效角色")
                        .flatMap(roleId -> validateScope(tenant, command)
                                .filterOrElse(scope -> !rules.existsOtherRule(tenant, target, editingId),
                                        scope -> "该角色在此资源下已配置规则")
                                .map(scope -> new ValidatedRule(target, scope, roleId))));
    }

    private Either<String, DataPermissionRuleScope> validateScope(String tenant, DataPermissionRuleCmd command) {
        return scopes.find(command.scope()).toEither("请选择已注册的数据权限范围")
                .flatMap(scope -> DataPermissionRuleScope.create(scope, command.departmentIds()))
                .filterOrElse(scope -> scope.departmentIds().isEmpty()
                                || rules.containsEnabledDepartments(tenant, scope.departmentIds()),
                        scope -> "请选择当前租户的有效部门");
    }

    /**
     * 已确认可用于创建或变更规则的目标和范围。
     *
     * @param target 当前租户的数据资源和角色
     * @param scope 数据范围及部门集合
     * @param roleId 要同步授权的角色标识
     */
    public record ValidatedRule(DataPermissionRuleTarget target, DataPermissionRuleScope scope, Long roleId) {
    }
}
