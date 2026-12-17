package com.github.zeng.alt.admin.domain.model.value;

import com.github.zeng.alt.security.data.scope.DataPermissionScope;
import io.vavr.control.Either;

import java.util.Set;

/**
 * 一条规则选择的数据范围及其部门集合。
 *
 * @param code 已注册的数据范围编码
 * @param departmentIds 该范围指定的部门
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record DataPermissionRuleScope(String code, Set<Long> departmentIds) {
    public DataPermissionRuleScope {
        departmentIds = Set.copyOf(departmentIds);
    }

    /** 写入时按范围的扩展定义校验部门集合，历史规则可从持久化状态恢复。 */
    public static Either<String, DataPermissionRuleScope> create(DataPermissionScope scope, Set<Long> departmentIds) {
        final boolean requiresDepartments = scope.requiresDepartments();
        if (requiresDepartments && departmentIds.isEmpty()) {
            return Either.left("请选择当前租户的有效部门");
        }
        if (!requiresDepartments && !departmentIds.isEmpty()) {
            return Either.left("只有指定部门范围可以关联部门");
        }
        return Either.right(new DataPermissionRuleScope(scope.code(), departmentIds));
    }
}
