package com.github.zeng.alt.security.data.model;

import java.util.Set;

/**
 * 单条角色数据授权；指定部门集合为空时不授予任何部门。
 *
 * @param scope 持久化的范围编码
 * @param departmentIds 规则关联的部门 ID
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record DataPermissionRule(String scope, Set<Long> departmentIds) {
    public DataPermissionRule {
        departmentIds = Set.copyOf(departmentIds);
    }
}
