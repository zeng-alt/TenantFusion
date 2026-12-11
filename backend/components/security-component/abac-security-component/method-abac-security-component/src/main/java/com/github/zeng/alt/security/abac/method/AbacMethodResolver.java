package com.github.zeng.alt.security.abac.method;

import com.github.zeng.alt.security.abac.AbacResourceResolver;
import com.github.zeng.alt.security.abac.AbacResourceType;
import com.github.zeng.alt.security.abac.spel.SpelAbacEvaluator;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.core.MethodIntrospector;
import org.springframework.util.ClassUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;

/**
 * 按权限缓存授权方法目录，为编辑器和服务端校验提供相同元数据。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public final class AbacMethodResolver implements SmartInitializingSingleton {
    private final ConfigurableListableBeanFactory beans;
    private final AbacAuthorizeAttributeRegistry registry;
    private final ObjectProvider<AbacResourceResolver> resources;
    private final ObjectProvider<AbacSchemaCustomizer> customizers;
    private final ObjectProvider<SpelAbacEvaluator> evaluator;
    private final Map<String, List<AbacAuthorizeAttribute>> methods = new ConcurrentHashMap<>();
    private final AbacTypeResolver types = new AbacTypeResolver();

    public AbacMethodResolver(ConfigurableListableBeanFactory beans, AbacAuthorizeAttributeRegistry registry,
            ObjectProvider<AbacResourceResolver> resources, ObjectProvider<AbacSchemaCustomizer> customizers,
            ObjectProvider<SpelAbacEvaluator> evaluator) {
        this.beans = beans;
        this.registry = registry;
        this.resources = resources;
        this.customizers = customizers;
        this.evaluator = evaluator;
    }

    @Override
    public void afterSingletonsInstantiated() {
        for (String name : beans.getBeanDefinitionNames()) {
            final Class<?> type = beans.getType(name, false);
            if (type == null) { continue; }
            final Class<?> target = ClassUtils.getUserClass(type);
            MethodIntrospector.selectMethods(target, (MethodIntrospector.MetadataLookup<AbacAuthorizeAttribute>) method ->
                    registry.getAttribute(method, target).getOrNull()).values().stream().distinct().forEach(attribute ->
                    methods.compute(attribute.permission(), (key, previous) -> {
                        final List<AbacAuthorizeAttribute> values = new ArrayList<>(previous == null ? List.of() : previous);
                        if (values.stream().noneMatch(value -> value.metadata().method().equals(attribute.metadata().method()))) {
                            values.add(attribute);
                        }
                        return List.copyOf(values);
                    }));
        }
    }

    public AbacSchemaDto getSchema(String permission) {
        final AbacSchemaBuilder builder = new AbacSchemaBuilder();
        customizers.orderedStream().forEach(customizer -> customizer.customize(builder));
        builder.field("principal", "id", String.class).field("principal", "tenant", String.class)
                .field("principal", "username", String.class).field("principal", "enabled", Boolean.class)
                .field("authentication", "name", String.class).field("authentication", "authenticated", Boolean.class)
                .field("authentication", "roles", List.class).field("authentication", "authorities", List.class)
                .field("env", "method", String.class).field("env", "path", String.class).field("env", "hour", Integer.class);
        final List<AbacAuthorizeAttribute> bindings = methods.getOrDefault(permission, List.of());
        bindings.stream().flatMap(attribute -> attribute.resources().stream()).distinct()
                .forEach(type -> addResourceFields(builder, type));
        final List<AbacFieldDto> globals = new ArrayList<>(builder.build());
        globals.add(new AbacFieldDto("tenant", "String", false, "服务端上下文", List.of()));
        globals.add(new AbacFieldDto("permission", "String", false, "服务端上下文", List.of()));
        globals.add(new AbacFieldDto("permitAll", "Boolean", false, "常量", List.of()));
        globals.add(new AbacFieldDto("denyAll", "Boolean", false, "常量", List.of()));
        return new AbacSchemaDto(permission,
                globals,
                bindings.stream().map(this::methodSchema).toList(),
                evaluator.orderedStream().flatMap(engine -> engine.functions().stream()).distinct().sorted().toList());
    }

    private void addResourceFields(AbacSchemaBuilder builder, Class<? extends AbacResourceResolver> type) {
        final AbacResourceType resourceType = type.getAnnotation(AbacResourceType.class);
        if (resourceType != null) {
            types.resourceFields(resourceType.value()).forEach(field -> builder.field("resource", field));
            return;
        }
        resources.orderedStream().filter(type::isInstance).<AbacResourceResolver<?>>map(resolver -> resolver)
                .forEach(resolver -> resolver.attributes()
                .forEach((name, fieldType) -> builder.field("resource", name, fieldType)));
    }

    /** 读取旧策略时，将历史 #aN 变量转成位置变量，保留业务参数声明名。 */
    public String canonicalCondition(String permission, String condition) {
        final List<AbacAuthorizeAttribute> bindings = methods.getOrDefault(permission, List.of());
        if (bindings.isEmpty() || !condition.contains("#a")) {
            return condition;
        }
        final int sharedParameterCount = bindings.stream()
                .mapToInt(attribute -> attribute.metadata().parameterTypes().size()).min().orElse(0);
        final Map<String, String> replacements = new LinkedHashMap<>();
        for (int index = 0; index < sharedParameterCount; index++) {
            final String alias = "a" + index;
            if (bindings.stream().noneMatch(attribute -> attribute.metadata().argumentIndices().containsKey(alias))) {
                replacements.put("#" + alias, "#p" + index);
            }
        }
        final var engine = evaluator.getIfAvailable();
        return engine == null ? condition : engine.canonicalVariables(condition, replacements);
    }

    private AbacMethodSchemaDto methodSchema(AbacAuthorizeAttribute attribute) {
        final AbacMethodDto metadata = attribute.metadata();
        final Map<Integer, String> declaredNameByIndex = new LinkedHashMap<>();
        metadata.argumentIndices().forEach((name, index) -> {
            if (!name.equals("p" + index) && !name.equals("root") && !name.equals("this")) {
                declaredNameByIndex.put(index, name);
            }
        });
        final List<AbacParameterDto> parameters = IntStream.range(0, metadata.parameterTypes().size())
                .mapToObj(index -> new AbacParameterDto("p" + index, index,
                        types.field("#p" + index, metadata.parameterTypes().get(index), "方法参数"),
                        declaredNameByIndex.getOrDefault(index, "")))
                .toList();
        return new AbacMethodSchemaDto(metadata.targetClass().getSimpleName() + "." + metadata.method().getName(),
                attribute.transactional(), parameters, types.field("returnObject", metadata.returnType(), "查询返回值"));
    }
}
