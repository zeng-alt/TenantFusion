package com.github.zeng.alt.security.data.scope;

import com.github.zeng.alt.security.data.column.DataColumnType;

import java.util.Map;
import java.util.Set;

/**
 * 单条范围策略的可见记录，所有字段条件按并集合并。
 *
 * @param all 是否覆盖当前租户的全部记录
 * @param self 是否包含当前用户归属的记录
 * @param departmentIds 获授权的部门 ID
 * @param valuesByColumn 自定义列编码与允许值，数值列使用十进制字符串
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record DataPermissionGrant(
        boolean all,
        boolean self,
        Set<Long> departmentIds,
        Map<String, Set<String>> valuesByColumn
) {
    /** 以业务列的允许值授予可见记录。 */
    public static DataPermissionGrant matching(DataColumnType column, Set<String> values) {
        return new DataPermissionGrant(false, false, Set.of(), Map.of(column.code(), Set.copyOf(values)));
    }
}
