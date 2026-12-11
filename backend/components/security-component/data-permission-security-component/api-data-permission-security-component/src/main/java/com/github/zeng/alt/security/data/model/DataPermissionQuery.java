package com.github.zeng.alt.security.data.model;

import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 已解析的数据范围，租户条件始终独立于授权范围。
 *
 * @param tenant 当前租户
 * @param userId 当前用户 ID
 * @param all 是否覆盖当前租户的全部记录
 * @param self 是否包含当前用户归属的记录
 * @param departmentIds 获授权的部门 ID
 * @param valuesByColumn 自定义列的允许值，多个列条件取并集
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record DataPermissionQuery(
        String tenant,
        String userId,
        boolean all,
        boolean self,
        Set<Long> departmentIds,
        Map<String, Set<String>> valuesByColumn
) {
    public DataPermissionQuery {
        departmentIds = Set.copyOf(departmentIds);
        valuesByColumn = valuesByColumn == null ? Map.of() : valuesByColumn.entrySet().stream()
                .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, entry -> Set.copyOf(entry.getValue())));
    }

    public DataPermissionQuery(String tenant, String userId, boolean all, boolean self, Set<Long> departmentIds) {
        this(tenant, userId, all, self, departmentIds, Map.of());
    }
}
