package com.github.zeng.alt.admin.infrastructure.security;

import com.github.zeng.alt.security.abac.AbacAuthorize;
import com.github.zeng.alt.security.data.annotation.DataPermission;
import com.github.zeng.alt.security.data.annotation.DataResource;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.core.MethodIntrospector;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.util.ClassUtils;
import org.springframework.util.StringUtils;

import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * JVM 启动和 AOT 构建共用的注解收集入口，不实例化业务 Bean。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
final class SecurityOperationDeclarations {
    private static final Pattern CODE = Pattern.compile("[a-zA-Z0-9_][a-zA-Z0-9_.:-]{0,127}");

    private SecurityOperationDeclarations() {
    }

    static List<Definition> discover(ConfigurableListableBeanFactory beans) {
        return Arrays.stream(beans.getBeanDefinitionNames())
                .map(name -> beans.getType(name, false))
                .filter(Objects::nonNull).map(ClassUtils::getUserClass).distinct()
                .flatMap(target -> MethodIntrospector.selectMethods(target,
                        (MethodIntrospector.MetadataLookup<List<Definition>>) method ->
                                declarations(target, method)).values().stream().flatMap(List::stream))
                .distinct().sorted(Comparator.comparing(Definition::kind)
                        .thenComparing(Definition::code).thenComparing(Definition::method)).toList();
    }

    private static List<Definition> declarations(Class<?> target, Method method) {
        if (Modifier.isStatic(method.getModifiers()) || Modifier.isPrivate(method.getModifiers())) {
            return null;
        }
        final DataPermission data = annotation(target, method, DataPermission.class);
        final AbacAuthorize abac = annotation(target, method, AbacAuthorize.class);
        if (data == null && abac == null) {
            return null;
        }
        final String signature = target.getName() + "#" + method.getName() + "("
                + String.join(",", Arrays.stream(method.getParameterTypes()).map(Class::getName).toList()) + ")";
        final var declarations = Stream.<Definition>builder();
        if (data != null) {
            final DataResource resource = AnnotatedElementUtils.findMergedAnnotation(data.resource(), DataResource.class);
            declarations.add(new Definition(SecurityOperationKind.DATA, data.permission(), data.name(),
                    data.resource().getName(), resource == null ? "" : resource.value(), signature, false));
        }
        if (abac != null) {
            declarations.add(new Definition(SecurityOperationKind.ABAC, abac.permission(), abac.name(),
                    "", "", signature, abac.requirePolicy()));
        }
        return declarations.build().toList();
    }

    private static <T extends Annotation> T annotation(Class<?> target, Method method, Class<T> type) {
        final T direct = AnnotatedElementUtils.findMergedAnnotation(method, type);
        return direct == null ? AnnotatedElementUtils.findMergedAnnotation(target, type) : direct;
    }

    /**
     * 写入 AOT 清单的单个方法声明。
     *
     * @param kind 权限类型
     * @param code 稳定的业务编码
     * @param name 展示名称
     * @param resourceType 数据资源实体类型
     * @param resource 数据资源显式编码
     * @param method 方法签名
     * @param requiresPolicy 是否要求 ABAC 策略
     * @author zeng-alt
     * @since 0.0.1-SNAPSHOT
     */
    record Definition(
        SecurityOperationKind kind,
        String code,
        String name,
        String resourceType,
        String resource,
        String method,
        boolean requiresPolicy
    ) {
        Definition {
            if (!CODE.matcher(code).matches()) {
                throw new IllegalArgumentException("Invalid security operation code " + code + " on " + method);
            }
            name = StringUtils.hasText(name) ? name : code;
        }
    }
}
