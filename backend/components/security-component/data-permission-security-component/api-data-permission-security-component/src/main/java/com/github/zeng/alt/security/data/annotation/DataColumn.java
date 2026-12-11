package com.github.zeng.alt.security.data.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 声明实体属性在数据范围中的用途。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Target({ElementType.FIELD, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
public @interface DataColumn {
    /** 列用途编码，与数据范围策略返回的字段编码一致。 */
    String value();

    /** 由实体新增监听器在插入前填充为空的属性。 */
    boolean fillOnInsert() default false;
}
