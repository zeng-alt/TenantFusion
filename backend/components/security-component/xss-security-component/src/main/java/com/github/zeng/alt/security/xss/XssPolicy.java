package com.github.zeng.alt.security.xss;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 声明请求体字段策略，方法或类型上的配置按 JSON 字段路径匹配。
 * STRUCTURED 字段保留给其业务解析器校验。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Target({ElementType.FIELD, ElementType.RECORD_COMPONENT, ElementType.PARAMETER, ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface XssPolicy {
    XssMode value();

    /** 相对当前请求体或 DTO 的 JSON 字段路径，数组元素沿用数组字段路径。 */
    String[] fields() default {};
}
