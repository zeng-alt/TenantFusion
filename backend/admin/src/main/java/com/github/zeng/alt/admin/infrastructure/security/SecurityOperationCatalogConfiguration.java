package com.github.zeng.alt.admin.infrastructure.security;

import com.github.zeng.alt.admin.domain.port.query.SecurityOperationVO;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import com.github.zeng.alt.tenant.api.TenantMetadata;
import com.github.zeng.alt.tenant.api.TenantMetadataProvider;
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.aot.BeanFactoryInitializationAotProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ResourceLoader;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * 构建时生成方法清单，应用启动后同步到主数据源。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Configuration(proxyBeanMethods = false)
@RegisterReflectionForBinding({SecurityOperationDeclarations.Definition.class, SecurityOperationVO.class})
public class SecurityOperationCatalogConfiguration {
    static final String MANIFEST = "META-INF/tenantfusion/security-operations.json";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Bean
    static BeanFactoryInitializationAotProcessor securityOperationCatalogAotProcessor() {
        return beans -> {
            if (beans.getParentBeanFactory() != null) {
                return null;
            }
            final var definitions = SecurityOperationDeclarations.discover(beans);
            if (definitions.isEmpty()) {
                return null;
            }
            return (context, code) -> {
                context.getGeneratedFiles().addResourceFile(MANIFEST, JSON.writeValueAsString(definitions));
                context.getRuntimeHints().resources().registerPattern(MANIFEST);
            };
        };
    }

    @Bean
    ApplicationRunner securityOperationCatalogSync(
            ConfigurableListableBeanFactory beans, ResourceLoader resources,
            SecurityOperationCatalog catalog,
            ObjectProvider<TenantMetadataProvider> tenantMetadata
    ) {
        return arguments -> {
            final var manifest = resources.getResource("classpath:" + MANIFEST);
            final List<SecurityOperationDeclarations.Definition> definitions;
            if (manifest.exists()) {
                try (final var input = manifest.getInputStream()) {
                    definitions = JSON.readValue(input, new TypeReference<>() { });
                }
            } else {
                definitions = SecurityOperationDeclarations.discover(beans);
            }
            forEachTenant(catalog.defaultTenantId(), tenantMetadata, ignored -> catalog.synchronize(definitions));
        };
    }

    static void forEachTenant(String defaultTenant, ObjectProvider<TenantMetadataProvider> metadata, Consumer<String> consumer) {
        final var tenantIds = metadata.stream().flatMap(provider -> provider.findAll().stream())
                .filter(TenantMetadata::enabled).map(TenantMetadata::tenantId).toList();
        Stream.concat(Stream.of(defaultTenant), tenantIds.stream()).distinct()
                .forEach(tenant -> withTenant(tenant, () -> consumer.accept(tenant)));
    }

    static void withTenant(String tenant, Runnable action) {
        withTenant(tenant, () -> {
            action.run();
            return true;
        });
    }

    static <T> T withTenant(String tenant, Supplier<T> action) {
        final String previous = TenantContextHolder.getTenantId();
        final String database = TenantContextHolder.getDatabase();
        final String schema = TenantContextHolder.getSchema();
        final var routing = TenantContextHolder.getRouting();
        try {
            TenantContextHolder.clear();
            TenantContextHolder.setTenantId(tenant);
            return action.get();
        } finally {
            TenantContextHolder.clear();
            TenantContextHolder.setTenantId(previous);
            TenantContextHolder.setDatabase(database);
            TenantContextHolder.setSchema(schema);
            TenantContextHolder.setRouting(routing);
        }
    }
}
