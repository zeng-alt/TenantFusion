package com.github.zeng.alt.workflow.service.impl;

import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.security.data.model.DataPermissionQuery;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import io.vavr.control.Option;
import org.springframework.security.access.AccessDeniedException;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 保存实例发起时的用户和部门，供流程引擎在分页前执行对应的范围条件。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
final class ProcessInstanceOwnership {
    static final String RESOURCE = "workflow-process-instance";
    static final String OWNER = "__workflowOwnerId";
    static final String DEPARTMENT = "__workflowDepartmentId";

    private ProcessInstanceOwnership() {
    }

    static Map<String, Object> variablesForStart(Map<String, Object> variables) {
        checkVariables(variables);
        final var startVariables = new HashMap<>(Option.of(variables).getOrElse(Map::of));
        Option.of(UserContextHolder.getSecurityUser()).peek(user -> {
            startVariables.put(OWNER, user.getId());
            if (user.getTenant().equals(TenantContextHolder.getTenantId()) && user.getIdentityDepartmentId() != null) {
                startVariables.put(DEPARTMENT, user.getIdentityDepartmentId());
            }
        });
        return startVariables;
    }

    static void checkVariables(Map<String, Object> variables) {
        if (variables != null && variables.keySet().stream().anyMatch(key ->
                OWNER.equals(key) || DEPARTMENT.equals(key) || key.startsWith("__wf") || "initiator".equals(key))) {
            throw new AccessDeniedException("流程实例归属由服务端维护");
        }
    }

    static Map<String, List<Object>> conditions(DataPermissionQuery scope) {
        if (!scope.valuesByColumn().isEmpty()) {
            throw new AccessDeniedException("流程实例查询未映射自定义数据权限字段");
        }
        if (scope.all()) {
            return Map.of();
        }
        final Map<String, List<Object>> conditions = new HashMap<>();
        if (scope.self()) {
            conditions.put(OWNER, List.of(scope.userId()));
        }
        if (!scope.departmentIds().isEmpty()) {
            conditions.put(DEPARTMENT, List.copyOf(scope.departmentIds()));
        }
        return Map.copyOf(conditions);
    }
}
