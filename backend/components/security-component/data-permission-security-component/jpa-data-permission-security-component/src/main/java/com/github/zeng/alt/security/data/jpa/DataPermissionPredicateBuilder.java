package com.github.zeng.alt.security.data.jpa;

import com.github.zeng.alt.security.data.jpa.DataPermissionEntityMapping.ColumnDto;
import com.github.zeng.alt.security.data.model.DataPermissionQuery;
import org.hibernate.metamodel.mapping.JdbcMapping;
import org.hibernate.persister.internal.SqlFragmentPredicate;
import org.hibernate.query.sqm.ComparisonOperator;
import org.hibernate.sql.ast.tree.expression.ColumnReference;
import org.hibernate.sql.ast.tree.predicate.ComparisonPredicate;
import org.hibernate.sql.ast.tree.predicate.InListPredicate;
import org.hibernate.sql.ast.tree.predicate.Junction;
import org.hibernate.sql.ast.tree.predicate.Predicate;
import org.hibernate.sql.exec.internal.JdbcParameterImpl;
import org.hibernate.sql.exec.spi.ExecutionContext;
import org.hibernate.sql.exec.spi.JdbcParameterBindings;
import org.hibernate.type.BasicTypeRegistry;
import org.springframework.core.convert.support.DefaultConversionService;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Collection;

/**
 * 在当前表别名下按授权范围构造 Hibernate SQL AST，所有授权值都使用 JDBC 参数。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
final class DataPermissionPredicateBuilder {
    private final String alias;
    private final BasicTypeRegistry types;

    DataPermissionPredicateBuilder(String alias, BasicTypeRegistry types) {
        this.alias = alias;
        this.types = types;
    }

    Predicate build(DataPermissionEntityMapping mapping, DataPermissionQuery scope) {
        DataPermissionColumnValues.requireMapped(scope, mapping.customColumns().keySet());
        final var tenant = equal(mapping.tenant(), scope.tenant());
        if (scope.all()) {
            return tenant;
        }
        final var visible = new Junction(Junction.Nature.DISJUNCTION);
        if (scope.self()) {
            final Object owner = DefaultConversionService.getSharedInstance()
                    .convert(scope.userId(), mapping.owner().type());
            visible.add(equal(mapping.owner(), owner));
        }
        if (!scope.departmentIds().isEmpty()) {
            visible.add(matches(mapping.department(), scope.departmentIds()));
        }
        scope.valuesByColumn().forEach((code, values) -> {
            if (!values.isEmpty()) {
                final ColumnDto field = mapping.customColumns().get(code);
                visible.add(matches(field, DataPermissionColumnValues.convert(values, field.type())));
            }
        });
        if (visible.isEmpty()) {
            return new SqlFragmentPredicate(DataPermissionMappingContributor.DENY);
        }
        return Predicate.combinePredicates(tenant, visible);
    }

    private Predicate matches(ColumnDto field, Collection<?> values) {
        if (values.size() == 1) {
            return equal(field, values.iterator().next());
        }
        final var column = column(field);
        final var predicate = new InListPredicate(column);
        values.forEach(value -> predicate.addExpression(new BoundParameter(column.getJdbcMapping(), value)));
        return predicate;
    }

    private Predicate equal(ColumnDto field, Object value) {
        final var column = column(field);
        final var parameter = new BoundParameter(column.getJdbcMapping(), value);
        return new ComparisonPredicate(column, ComparisonOperator.EQUAL, parameter);
    }

    private ColumnReference column(ColumnDto field) {
        return new ColumnReference(alias, field.column(), false, null, types.getRegisteredType(field.type()));
    }

    // 权限参数由本次查询快照提供，不在业务 JPQL 的参数列表中。
    private static final class BoundParameter extends JdbcParameterImpl {
        private final Object value;

        BoundParameter(JdbcMapping mapping, Object value) {
            super(mapping);
            this.value = value;
        }

        @Override
        public void bindParameterValue(
                PreparedStatement statement,
                int position,
                JdbcParameterBindings bindings,
                ExecutionContext context
        ) throws SQLException {
            bindParameterValue(getJdbcMapping(), statement, value, position, context);
        }
    }
}
