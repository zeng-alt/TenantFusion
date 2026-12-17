package com.github.zeng.alt.security.data.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 为受保护的数据资源声明稳定编码。非 JPA 资源通过业务查询应用权限范围。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Inherited
public @interface DataResource {
    String value();

    /** 管理目录中的资源名称，省略时展示资源编码。 */
    String name() default "";

    /** 是否要求所有读取都处于权限作用域。逐个迁移查询的实体可显式保留已有的作用域外读取。 */
    boolean requireScope() default true;
}
