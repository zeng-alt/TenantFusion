package com.github.zeng.alt.security.data.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 在方法调用期间启用目标实体的数据权限 SQL 过滤。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Inherited
public @interface DataPermission {
    Class<?> resource();

    String permission();

    String name() default "";

    /** 由调用方法中的 DataPermissionJpaTemplate 执行过滤时关闭自动过滤。 */
    boolean applyFilter() default true;
}
