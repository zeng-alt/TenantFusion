package com.github.zeng.alt.security.data.jpa;

import org.hibernate.Filter;
import org.hibernate.MappingException;
import org.hibernate.cache.spi.access.CollectionDataAccess;
import org.hibernate.cache.spi.access.EntityDataAccess;
import org.hibernate.cache.spi.access.NaturalIdDataAccess;
import org.hibernate.mapping.Collection;
import org.hibernate.mapping.PersistentClass;
import org.hibernate.metamodel.spi.RuntimeModelCreationContext;
import org.hibernate.persister.collection.BasicCollectionPersister;
import org.hibernate.persister.collection.CollectionPersister;
import org.hibernate.persister.collection.OneToManyPersister;
import org.hibernate.persister.entity.EntityPersister;
import org.hibernate.persister.entity.SingleTableEntityPersister;
import org.hibernate.persister.internal.StandardPersisterClassResolver;
import org.hibernate.sql.ast.spi.SqlAstCreationState;
import org.hibernate.sql.ast.tree.from.TableGroup;
import org.hibernate.sql.ast.tree.predicate.Predicate;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import static com.github.zeng.alt.security.data.jpa.DataPermissionMappingContributor.PREFIX;

/**
 * 只为带有权限标记的映射替换 Hibernate 的持久化实现，沿用原有实体和关联的条件落点。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public final class DataPermissionPersisterResolver extends StandardPersisterClassResolver {
    private static final long serialVersionUID = 1L;

    @Override
    public Class<? extends EntityPersister> getEntityPersisterClass(PersistentClass model) {
        final var standard = super.getEntityPersisterClass(model);
        final String name = PREFIX + model.getJpaEntityName();
        if (model.getFilters().stream().noneMatch(filter -> filter.getName().equals(name))) {
            return standard;
        }
        if (standard != SingleTableEntityPersister.class) {
            throw new MappingException("Data permission requires a single table: " + model.getEntityName());
        }
        return ScopedEntityPersister.class;
    }

    @Override
    public Class<? extends CollectionPersister> getCollectionPersisterClass(Collection model) {
        if (model.isOneToMany()
                && model.getFilters().stream().anyMatch(filter -> filter.getName().startsWith(PREFIX))) {
            return ScopedOneToManyPersister.class;
        }
        if (model.getManyToManyFilters().stream().anyMatch(filter -> filter.getName().startsWith(PREFIX))) {
            return ScopedManyToManyPersister.class;
        }
        return super.getCollectionPersisterClass(model);
    }

    /** 只消费当前资源的标记，租户和其他 Hibernate Filter 仍由原实现处理。 */
    private static Map<String, Filter> applyScope(
            EntityPersister target,
            Consumer<Predicate> predicates,
            TableGroup group,
            boolean qualified,
            Map<String, Filter> filters
    ) {
        final String name = PREFIX + target.getJpaEntityName();
        final Filter marker = filters.get(name);
        if (marker == null) {
            return filters;
        }
        final var mapping = ((DataPermissionMappingContributor.ScopeFilter) marker.getFilterDefinition()).mapping;
        if (!DataPermissionContext.canReadWithoutScope(mapping.requireScope())) {
            final var scope = DataPermissionContext.require(mapping.entity());
            final String alias = qualified ? target.getFilterAliasGenerator(group).getAlias(null) : null;
            final var types = target.getFactory().getTypeConfiguration().getBasicTypeRegistry();
            predicates.accept(new DataPermissionPredicateBuilder(alias, types).build(mapping, scope));
        }
        final var remaining = new HashMap<>(filters);
        remaining.remove(name);
        return remaining;
    }

    /** 将实体权限与原有查询条件合并。 */
    public static final class ScopedEntityPersister extends SingleTableEntityPersister {
        public ScopedEntityPersister(
                PersistentClass model,
                EntityDataAccess cache,
                NaturalIdDataAccess naturalIds,
                RuntimeModelCreationContext context
        ) {
            super(model, cache, naturalIds, context);
        }

        @Override
        public void applyFilterRestrictions(
                Consumer<Predicate> predicates,
                TableGroup group,
                boolean qualified,
                Map<String, Filter> filters,
                boolean byKey,
                SqlAstCreationState state
        ) {
            final var remaining = applyScope(this, predicates, group, qualified, filters);
            super.applyFilterRestrictions(predicates, group, qualified, remaining, byKey, state);
        }
    }

    /** 一对多的权限作用于子表。 */
    public static final class ScopedOneToManyPersister extends OneToManyPersister {
        public ScopedOneToManyPersister(
                Collection model,
                CollectionDataAccess cache,
                RuntimeModelCreationContext context
        ) {
            super(model, cache, context);
        }

        @Override
        public void applyFilterRestrictions(
                Consumer<Predicate> predicates,
                TableGroup group,
                boolean qualified,
                Map<String, Filter> filters,
                boolean byKey,
                SqlAstCreationState state
        ) {
            final var remaining = applyScope(getElementPersister(), predicates, group, qualified, filters);
            super.applyFilterRestrictions(predicates, group, qualified, remaining, byKey, state);
        }
    }

    /** 多对多的权限作用于目标实体表，关联表保留自身的过滤器。 */
    public static final class ScopedManyToManyPersister extends BasicCollectionPersister {
        public ScopedManyToManyPersister(
                Collection model,
                CollectionDataAccess cache,
                RuntimeModelCreationContext context
        ) {
            super(model, cache, context);
        }

        @Override
        public void applyBaseManyToManyRestrictions(
                Consumer<Predicate> predicates,
                TableGroup group,
                boolean qualified,
                Map<String, Filter> filters,
                Set<String> declarations,
                SqlAstCreationState state
        ) {
            final var remaining = applyScope(getElementPersister(), predicates, group, qualified, filters);
            super.applyBaseManyToManyRestrictions(predicates, group, qualified, remaining, declarations, state);
        }
    }
}
