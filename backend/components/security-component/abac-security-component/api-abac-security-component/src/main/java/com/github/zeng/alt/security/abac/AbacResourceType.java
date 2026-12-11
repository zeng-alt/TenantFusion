package com.github.zeng.alt.security.abac;

import org.springframework.stereotype.Component;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 将资源解析器注册为 Spring 组件，并声明用于生成资源目录和授权上下文的 record。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Component
public @interface AbacResourceType {
    Class<? extends Record> value();
}
