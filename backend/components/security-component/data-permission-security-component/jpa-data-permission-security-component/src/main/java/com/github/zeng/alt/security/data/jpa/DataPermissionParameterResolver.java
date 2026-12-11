package com.github.zeng.alt.security.data.jpa;

import com.github.zeng.alt.security.data.model.DataPermissionQuery;
import org.springframework.core.convert.support.DefaultConversionService;

import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/**
 * 在 JDBC 参数绑定时读取当前方法快照，不把用户值拼接进 SQL。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
final class DataPermissionParameterResolver implements Supplier<Object> {
    private final DataPermissionEntityMapping mapping;
    private final String parameter;

    DataPermissionParameterResolver(DataPermissionEntityMapping mapping, String parameter) {
        this.mapping = mapping;
        this.parameter = parameter;
    }

    @Override
    public Object get() {
        final boolean unscoped = DataPermissionContext.canReadWithoutScope(mapping.requireScope());
        if (parameter.equals("internalRead")) {
            return unscoped;
        }
        if (parameter.startsWith("hasColumn_") || parameter.startsWith("column_")) {
            return customColumn(unscoped);
        }
        if (unscoped) {
            return switch (parameter) {
                case "tenant" -> "";
                case "owner" -> owner("0");
                case "departments" -> List.of(0L);
                default -> false;
            };
        }
        final DataPermissionQuery scope = DataPermissionContext.require(mapping.entity());
        if (parameter.equals("allRows")) {
            DataPermissionColumnValues.requireMapped(scope, mapping.customColumns().keySet());
            return scope.all();
        }
        return switch (parameter) {
            case "tenant" -> scope.tenant();
            case "owner" -> owner(scope.userId());
            case "self" -> scope.self();
            case "hasDepartments" -> !scope.departmentIds().isEmpty();
            case "departments" -> scope.departmentIds().isEmpty() ? List.of(0L) : List.copyOf(scope.departmentIds());
            default -> throw new IllegalArgumentException("Unknown data permission parameter: " + parameter);
        };
    }

    private Object customColumn(boolean unscoped) {
        final String code = parameter.substring(parameter.indexOf('_') + 1);
        final Set<String> values = unscoped ? Set.of()
                : DataPermissionContext.require(mapping.entity()).valuesByColumn().getOrDefault(code, Set.of());
        if (parameter.startsWith("hasColumn_")) {
            return !values.isEmpty();
        }
        final Class<?> type = mapping.customColumns().get(code).type();
        if (values.isEmpty()) {
            return type == String.class ? List.of("") : List.of(0L);
        }
        return DataPermissionColumnValues.convert(values, type);
    }

    private Object owner(String userId) {
        return DefaultConversionService.getSharedInstance().convert(userId, mapping.owner().type());
    }
}
