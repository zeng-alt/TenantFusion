package com.github.zeng.alt.security.data.jpa;

import com.github.zeng.alt.security.data.annotation.DataColumn;
import com.github.zeng.alt.security.data.column.DataColumnType;
import com.github.zeng.alt.security.data.annotation.DataResource;
import org.hibernate.MappingException;
import org.hibernate.annotations.TenantId;
import org.hibernate.dialect.Dialect;
import org.hibernate.mapping.PersistentClass;
import org.hibernate.mapping.Property;

import java.lang.reflect.AnnotatedElement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 从 Hibernate 的实际属性映射解析数据权限列，支持继承与属性访问。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
record DataPermissionEntityMapping(
        Class<?> entity,
        String resource,
        boolean requireScope,
        ColumnDto tenant,
        ColumnDto owner,
        ColumnDto department,
        Map<String, ColumnDto> customColumns
) {
    static DataPermissionEntityMapping from(PersistentClass binding, Dialect dialect) {
        final Class<?> entity = binding.getMappedClass();
        final DataResource annotation = entity.getAnnotation(DataResource.class);
        final String resource = annotation.value();
        if (resource.isBlank() || binding.getJoinClosureSpan() != 0 || binding.isJoinedSubclass()) {
            throw new MappingException("Invalid or multi-table data permission resource: " + entity.getName());
        }
        final Map<String, ColumnDto> columns = new LinkedHashMap<>();
        final var properties = new ArrayList<>(binding.getPropertyClosure());
        if (binding.getIdentifierProperty() != null) {
            properties.add(binding.getIdentifierProperty());
        }
        properties.forEach(property -> register(columns, binding, property, dialect));
        final var tenant = requiredColumn(columns, DataColumnType.TENANT, entity);
        final var owner = requiredColumn(columns, DataColumnType.OWNER, entity);
        final var department = requiredColumn(columns, DataColumnType.DEPARTMENT, entity);
        return new DataPermissionEntityMapping(entity, resource, annotation.requireScope(),
                tenant, owner, department, Map.copyOf(columns));
    }

    private static ColumnDto requiredColumn(Map<String, ColumnDto> columns, String code, Class<?> entity) {
        final var column = columns.remove(code);
        if (column == null) {
            throw new MappingException("Missing data permission column " + code + " on " + entity.getName());
        }
        return column;
    }

    private static void register(
            Map<String, ColumnDto> columns, PersistentClass binding, Property property, Dialect dialect
    ) {
        final var member = (AnnotatedElement) property.getGetter(binding.getMappedClass()).getMember();
        final DataColumn annotation = member.getAnnotation(DataColumn.class);
        if (annotation == null && !member.isAnnotationPresent(TenantId.class)) {
            return;
        }
        final String role = annotation == null ? DataColumnType.TENANT : annotation.value();
        final Class<?> type = property.getType().getReturnedClass();
        final boolean valid = switch (role) {
            case DataColumnType.TENANT -> type == String.class;
            case DataColumnType.OWNER -> type == String.class || type == Long.class || type == long.class;
            case DataColumnType.DEPARTMENT -> type == Long.class || type == long.class;
            default -> DataPermissionColumnValues.supports(role, type);
        };
        if (!valid || property.getColumnSpan() != 1 || property.getValue().hasFormula()
                || property.getValue().getTable() != binding.getTable()) {
            throw new MappingException("Invalid data permission column: " + property.getName());
        }
        final var column = new ColumnDto(property.getName(), property.getColumns().getFirst().getQuotedName(dialect),
                type, property == binding.getIdentifierProperty());
        if (columns.putIfAbsent(role, column) != null) {
            throw new MappingException("Duplicate data permission column: " + role);
        }
    }

    record ColumnDto(String property, String column, Class<?> type, boolean identifier) { }
}
