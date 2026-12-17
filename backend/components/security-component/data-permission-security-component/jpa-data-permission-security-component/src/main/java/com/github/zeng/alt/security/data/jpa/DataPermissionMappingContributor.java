package com.github.zeng.alt.security.data.jpa;

import com.github.zeng.alt.security.data.annotation.DataResource;
import org.hibernate.MappingException;
import org.hibernate.boot.ResourceStreamLocator;
import org.hibernate.boot.spi.AdditionalMappingContributions;
import org.hibernate.boot.spi.AdditionalMappingContributor;
import org.hibernate.boot.spi.InFlightMetadataCollector;
import org.hibernate.boot.spi.MetadataBuildingContext;
import org.hibernate.engine.config.spi.ConfigurationService;
import org.hibernate.engine.spi.FilterDefinition;
import org.hibernate.mapping.Collection;
import org.hibernate.mapping.ManyToOne;
import org.hibernate.mapping.OneToMany;
import org.hibernate.mapping.PersistentClass;

import java.util.Map;

/**
 * 在 Hibernate 构建持久化元数据时，为受保护的实体和集合注册权限标记。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public final class DataPermissionMappingContributor implements AdditionalMappingContributor {
    static final String DENY = "1=0";
    static final String PREFIX = "alt_data_permission_";

    @Override
    public void contribute(
            AdditionalMappingContributions contributions,
            InFlightMetadataCollector metadata,
            ResourceStreamLocator resources,
            MetadataBuildingContext context
    ) {
        metadata.getEntityBindings().stream()
                .filter(binding -> binding.getMappedClass().isAnnotationPresent(DataResource.class))
                .forEach(binding -> register(binding, metadata, context));
        // 集合的元素映射在第二阶段才完整；实体 Filter 不会自动成为关联 JOIN 的集合 Filter。
        metadata.addSecondPass(bindings -> metadata.getCollectionBindings().forEach(collection ->
                registerCollection(collection, bindings)));
    }

    private void registerCollection(
            Collection collection, Map<String, PersistentClass> bindings
    ) {
        final String entityName;
        if (collection.getElement() instanceof OneToMany element) {
            entityName = element.getReferencedEntityName();
        } else if (collection.getElement() instanceof ManyToOne element) {
            entityName = element.getReferencedEntityName();
        } else {
            return;
        }
        final PersistentClass target = bindings.get(entityName);
        if (target == null || !target.getMappedClass().isAnnotationPresent(DataResource.class)) {
            return;
        }
        final String filter = PREFIX + target.getJpaEntityName();
        if (collection.getElement() instanceof OneToMany) {
            collection.addFilter(filter, DENY, false, Map.of(), Map.of());
            return;
        }
        collection.addManyToManyFilter(filter, DENY, false, Map.of(), Map.of());
    }

    private void register(PersistentClass binding, InFlightMetadataCollector metadata, MetadataBuildingContext context) {
        final var settings = context.getBootstrapContext().getServiceRegistry()
                .getService(ConfigurationService.class).getSettings();
        // 查询缓存键不包含由当前权限快照构建的 SQL AST 参数。
        if (Boolean.parseBoolean(String.valueOf(settings.get("hibernate.cache.use_query_cache")))
                || binding.getCacheConcurrencyStrategy() != null) {
            throw new MappingException("Data permission resources cannot use query or entity second-level caches");
        }
        final var mapping = DataPermissionEntityMapping.from(binding, metadata.getDatabase().getDialect());
        final String name = PREFIX + binding.getJpaEntityName();
        metadata.addFilterDefinition(new ScopeFilter(name, mapping));
        binding.addFilter(name, DENY, false, Map.of(), Map.of());
    }

    // Hibernate 据此识别受范围影响的查询和主键加载，避免复用其他范围的计划。
    // 由 Persister 在创建 SQL AST 时替换，未经替换的标记默认拒绝。
    static final class ScopeFilter extends FilterDefinition {
        private static final long serialVersionUID = 1L;
        final DataPermissionEntityMapping mapping;

        ScopeFilter(String name, DataPermissionEntityMapping mapping) {
            super(name, DENY, true, true, Map.of(), Map.of());
            this.mapping = mapping;
        }
    }
}
