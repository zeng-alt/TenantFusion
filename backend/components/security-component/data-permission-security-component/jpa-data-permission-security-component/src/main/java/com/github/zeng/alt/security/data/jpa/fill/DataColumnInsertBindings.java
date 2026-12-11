package com.github.zeng.alt.security.data.jpa.fill;

import com.github.zeng.alt.security.data.annotation.DataColumn;
import io.vavr.control.Try;
import jakarta.persistence.Column;
import jakarta.persistence.Transient;
import org.jspecify.annotations.Nullable;
import org.springframework.aot.AotDetector;
import org.springframework.aot.hint.ExecutableMode;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.beans.BeanUtils;
import org.springframework.core.io.ClassPathResource;
import org.springframework.util.ClassUtils;
import org.springframework.util.ReflectionUtils;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.lang.reflect.Field;
import java.lang.reflect.Member;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 缓存实体新增时的访问器。AOT 运行时使用构建生成的成员清单。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
final class DataColumnInsertBindings {
    static final String MANIFEST = "META-INF/tenantfusion/data-column-insert.json";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final Map<Class<?>, List<Binding>> bindings = new ConcurrentHashMap<>();
    private final Map<String, List<Reference>> references;

    DataColumnInsertBindings(ClassLoader loader) {
        references = AotDetector.useGeneratedArtifacts() ? loadManifest(loader) : Map.of();
    }

    List<Binding> forEntity(Class<?> type) {
        return bindings.computeIfAbsent(type, entity -> AotDetector.useGeneratedArtifacts()
                ? references.getOrDefault(entity.getName(), List.of()).stream()
                        .map(reference -> reference.bind(entity.getClassLoader())).toList()
                : discover(entity));
    }

    private static Map<String, List<Reference>> loadManifest(ClassLoader loader) {
        final var resource = new ClassPathResource(MANIFEST, loader);
        if (!resource.exists()) {
            return Map.of();
        }
        return Try.of(() -> {
            try (final var input = resource.getInputStream()) {
                return JSON.readValue(input, new TypeReference<List<Reference>>() { });
            }
        }).getOrElseThrow(error -> new IllegalStateException("无法读取数据权限字段填充清单", error))
                .stream().collect(Collectors.groupingBy(Reference::entity));
    }

    static String manifest(List<Reference> items) {
        return JSON.writeValueAsString(items);
    }

    static List<Binding> discover(Class<?> entity) {
        final List<Binding> result = new ArrayList<>();
        ReflectionUtils.doWithFields(entity, field -> {
            final var column = field.getAnnotation(DataColumn.class);
            if (column != null && column.fillOnInsert()) {
                validate(field, field.getType(), field.getAnnotation(Column.class), field.isAnnotationPresent(Transient.class));
                if (Modifier.isFinal(field.getModifiers())) {
                    throw invalid(field);
                }
                result.add(new Binding(column.value(), field, null));
            }
        });
        ReflectionUtils.doWithMethods(entity, getter -> {
            final var column = getter.getAnnotation(DataColumn.class);
            if (column != null && column.fillOnInsert()) {
                validate(getter, getter.getReturnType(), getter.getAnnotation(Column.class),
                        getter.isAnnotationPresent(Transient.class));
                final var property = BeanUtils.findPropertyForMethod(getter, entity);
                if (property == null || !getter.equals(property.getReadMethod()) || property.getWriteMethod() == null) {
                    throw invalid(getter);
                }
                result.add(new Binding(column.value(), getter, property.getWriteMethod()));
            }
        }, ReflectionUtils.USER_DECLARED_METHODS);
        return List.copyOf(result);
    }

    private static void validate(Member member, Class<?> type, @Nullable Column column, boolean transientProperty) {
        if (type.isPrimitive() || Modifier.isStatic(member.getModifiers()) || transientProperty
                || column != null && !column.insertable()) {
            throw invalid(member);
        }
    }

    private static IllegalStateException invalid(Member member) {
        return new IllegalStateException("新增默认值需要可写、可空的持久化属性: " + member);
    }

    record Binding(String code, Member reader, @Nullable Method setter) {
        @Nullable Object read(Object entity) {
            if (reader instanceof Field field) {
                ReflectionUtils.makeAccessible(field);
                return ReflectionUtils.getField(field, entity);
            }
            final var getter = (Method) reader;
            ReflectionUtils.makeAccessible(getter);
            return ReflectionUtils.invokeMethod(getter, entity);
        }

        void write(Object entity, Object value) {
            final Class<?> type = reader instanceof Field field ? field.getType() : ((Method) reader).getReturnType();
            if (!type.isInstance(value)) {
                throw new IllegalStateException("数据权限列默认值类型不匹配: " + code + " -> " + reader);
            }
            if (reader instanceof Field field) {
                ReflectionUtils.makeAccessible(field);
                ReflectionUtils.setField(field, entity, value);
                return;
            }
            ReflectionUtils.makeAccessible(setter);
            ReflectionUtils.invokeMethod(setter, entity, value);
        }

        Reference register(Class<?> entity, RuntimeHints hints) {
            final var reflection = hints.reflection();
            if (reader instanceof Field field) {
                reflection.registerField(field);
                return new Reference(entity.getName(), code, field.getDeclaringClass().getName(), field.getName(),
                        null, null, null);
            }
            final var getter = (Method) reader;
            reflection.registerMethod(getter, ExecutableMode.INVOKE);
            reflection.registerMethod(setter, ExecutableMode.INVOKE);
            return new Reference(entity.getName(), code, getter.getDeclaringClass().getName(), getter.getName(),
                    setter.getDeclaringClass().getName(), setter.getName(), setter.getParameterTypes()[0].getName());
        }
    }

    record Reference(
            String entity,
            String code,
            String owner,
            String name,
            @Nullable String setterOwner,
            @Nullable String setterName,
            @Nullable String setterParameter
    ) {
        Binding bind(ClassLoader loader) {
            final Class<?> declaringClass = ClassUtils.resolveClassName(owner, loader);
            return Try.of(() -> {
                if (setterName == null) {
                    return new Binding(code, declaringClass.getDeclaredField(name), null);
                }
                final var getter = declaringClass.getDeclaredMethod(name);
                final var writer = ClassUtils.resolveClassName(setterOwner, loader);
                final var parameter = ClassUtils.resolveClassName(setterParameter, loader);
                return new Binding(code, getter, writer.getDeclaredMethod(setterName, parameter));
            }).getOrElseThrow(error -> new IllegalStateException("无法恢复数据权限字段填充访问器: " + owner + "." + name, error));
        }
    }
}
