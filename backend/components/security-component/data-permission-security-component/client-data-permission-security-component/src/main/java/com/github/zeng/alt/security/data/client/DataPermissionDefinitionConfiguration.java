package com.github.zeng.alt.security.data.client;

import com.github.zeng.alt.security.data.annotation.DataPermission;
import com.github.zeng.alt.security.data.remote.dto.DataPermissionDefinitionDto;
import com.github.zeng.alt.security.data.remote.dto.DataPermissionDefinitionsCmd;
import com.github.zeng.alt.security.data.annotation.DataResource;
import com.github.zeng.alt.security.data.core.DataPermissionProperties;
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;
import org.springframework.beans.factory.aot.BeanFactoryInitializationAotProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.MethodIntrospector;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.io.ResourceLoader;
import org.springframework.util.ClassUtils;
import org.springframework.util.StringUtils;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 收集客户端注解并将完整权限清单发布给 Admin。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Configuration(proxyBeanMethods = false)
@RegisterReflectionForBinding(DataPermissionDefinitionConfiguration.Declaration.class)
public class DataPermissionDefinitionConfiguration {
    static final String MANIFEST = "META-INF/tenantfusion/data-permission-client.json";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Bean
    static BeanFactoryInitializationAotProcessor dataPermissionClientAotProcessor() {
        return beans -> {
            if (beans.getParentBeanFactory() != null) {
                return null;
            }
            final var declarations = discover(beans);
            return (context, code) -> {
                context.getGeneratedFiles().addResourceFile(MANIFEST, JSON.writeValueAsString(declarations));
                context.getRuntimeHints().resources().registerPattern(MANIFEST);
            };
        };
    }

    @Bean
    @ConditionalOnProperty(prefix = "security.data-permission.client", name = "publish-definitions", havingValue = "true",
            matchIfMissing = true)
    ApplicationRunner dataPermissionDefinitionPublisher(
            ConfigurableListableBeanFactory beans, ResourceLoader resources,
            DataPermissionProperties properties, DataPermissionFeignClient client
    ) {
        return args -> {
            final var manifest = resources.getResource("classpath:" + MANIFEST);
            final List<Declaration> declarations;
            if (manifest.exists()) {
                try (final var input = manifest.getInputStream()) {
                    declarations = JSON.readValue(input, new TypeReference<>() { });
                }
            } else {
                declarations = discover(beans);
            }
            final var definitions = declarations.stream().map(declaration -> definition(declaration, properties))
                    .distinct().toList();
            if (!Boolean.TRUE.equals(client.replace(new DataPermissionDefinitionsCmd(definitions)))) {
                throw new IllegalStateException("管理端未确认数据权限登记");
            }
        };
    }

    private static List<Declaration> discover(ConfigurableListableBeanFactory beans) {
        return Arrays.stream(beans.getBeanDefinitionNames()).map(name -> beans.getType(name, false))
                .filter(Objects::nonNull).map(ClassUtils::getUserClass).distinct()
                .flatMap(type -> MethodIntrospector.selectMethods(type,
                        (MethodIntrospector.MetadataLookup<DataPermission>) method -> {
                            if (Modifier.isStatic(method.getModifiers()) || Modifier.isPrivate(method.getModifiers())) {
                                return null;
                            }
                            final var direct = AnnotatedElementUtils.findMergedAnnotation(method, DataPermission.class);
                            return direct == null ? AnnotatedElementUtils.findMergedAnnotation(type, DataPermission.class) : direct;
                        }).values().stream())
                .map(annotation -> {
                    final var resource = AnnotatedElementUtils.findMergedAnnotation(annotation.resource(), DataResource.class);
                    return new Declaration(annotation.permission(), annotation.name(), annotation.resource().getName(),
                            resource == null ? "" : resource.value());
                }).distinct().toList();
    }

    private static DataPermissionDefinitionDto definition(Declaration declaration, DataPermissionProperties properties) {
        final String resource = StringUtils.hasText(declaration.resource()) ? declaration.resource()
                : properties.getResources().entrySet().stream()
                        .filter(entry -> entry.getValue().getEntity().getName().equals(declaration.entity()))
                        .map(Map.Entry::getKey).findFirst().orElseThrow(() ->
                                new IllegalArgumentException("未定义数据权限资源 " + declaration.entity()));
        return new DataPermissionDefinitionDto(declaration.code(),
                StringUtils.hasText(declaration.name()) ? declaration.name() : declaration.code(), resource);
    }

    /**
     * AOT 构建阶段能够直接解析的权限注解信息。
     *
     * @param code 业务权限编码
     * @param name 显示名称
     * @param entity 实体类名
     * @param resource 注解声明的数据资源
     * @author zeng-alt
     * @since 0.0.1-SNAPSHOT
     */
    public record Declaration(String code, String name, String entity, String resource) {
    }
}
