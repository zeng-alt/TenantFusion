package com.github.zeng.alt.security.data.jpa;

import com.github.zeng.alt.security.data.column.DataColumnType;
import com.github.zeng.alt.security.data.model.DataPermissionQuery;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 将跨服务传输的列允许值转换成映射字段的 Java 类型。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
final class DataPermissionColumnValues {
    private static final Pattern CODE_PATTERN = Pattern.compile("[A-Z][A-Z0-9_]{0,63}");
    private static final Set<String> RESERVED = Set.of(
            DataColumnType.TENANT, DataColumnType.OWNER, DataColumnType.DEPARTMENT);

    private DataPermissionColumnValues() {
    }

    static boolean supports(String code, Class<?> type) {
        return CODE_PATTERN.matcher(code).matches() && !RESERVED.contains(code)
                && (type == String.class || type == Long.class || type == long.class);
    }

    static void requireMapped(DataPermissionQuery scope, Set<String> mappedColumns) {
        if (!mappedColumns.containsAll(scope.valuesByColumn().keySet())) {
            throw new AccessDeniedException("Data permission scope contains an unmapped column");
        }
    }

    static List<?> convert(Set<String> values, Class<?> type) {
        return type == String.class ? List.copyOf(values) : values.stream().map(Long::valueOf).toList();
    }
}
