package com.github.zeng.alt.security.data.jpa;

import com.github.zeng.alt.security.data.DataPermissionTemplate;
import com.github.zeng.alt.security.data.jpa.DataPermissionMappingContributor.ScopeFilter;
import com.github.zeng.alt.security.data.model.DataPermissionQuery;
import io.vavr.control.Either;
import jakarta.persistence.EntityManager;
import org.hibernate.engine.spi.SessionFactoryImplementor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * 方法拦截与链式查询共用 Hibernate 在启动时解析的资源映射及只读授权作用域。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public final class DataPermissionJpaTemplate {
    private final EntityManager entityManager;
    private final DataPermissionTemplate permissions;
    private final TransactionTemplate transaction;
    private final Map<Class<?>, DataPermissionEntityMapping> mappings;

    public DataPermissionJpaTemplate(
            EntityManager entityManager,
            DataPermissionTemplate permissions,
            PlatformTransactionManager transactions
    ) {
        this.entityManager = entityManager;
        this.permissions = permissions;
        transaction = new TransactionTemplate(transactions);
        transaction.setReadOnly(true);
        final var factory = entityManager.getEntityManagerFactory().unwrap(SessionFactoryImplementor.class);
        mappings = factory.getAutoEnabledFilters().stream()
                .filter(ScopeFilter.class::isInstance)
                .map(filter -> ((ScopeFilter) filter).mapping)
                .collect(Collectors.toUnmodifiableMap(DataPermissionEntityMapping::entity, Function.identity()));
    }

    public <T> DataPermissionJpaBuilder<T> query(Class<T> entity) {
        final var mapping = requireMapping(entity);
        if (!entityManager.getMetamodel().entity(entity).hasSingleIdAttribute()) {
            throw new IllegalArgumentException("Data permissions require a single entity ID: " + mapping.resource());
        }
        return new DataPermissionJpaBuilder<>(entityManager, entity, this, mapping);
    }

    DataPermissionEntityMapping requireMapping(Class<?> entity) {
        final var mapping = mappings.get(entity);
        if (mapping == null) {
            throw new IllegalArgumentException("Entity is not registered for data permissions: " + entity.getName());
        }
        return mapping;
    }

    <R> Either<String, R> execute(DataPermissionEntityMapping mapping, Supplier<R> query) {
        return DataPermissionContext.readPolicy(() -> permissions.resource(mapping.resource()).get())
                .map(scope -> execute(mapping.entity(), scope, query));
    }

    private <R> R execute(Class<?> entity, DataPermissionQuery scope, Supplier<R> query) {
        if (scope.tenant() == null || scope.tenant().isBlank() || scope.userId() == null || scope.userId().isBlank()) {
            throw new AccessDeniedException("Data permission subject requires a tenant and user ID");
        }
        try (final var ignored = DataPermissionContext.open(entity, scope)) {
            return transaction.execute(status -> {
                DataPermissionLoadListener.validateManaged(entityManager);
                return query.get();
            });
        }
    }
}
