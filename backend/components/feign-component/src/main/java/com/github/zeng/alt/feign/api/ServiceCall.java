package com.github.zeng.alt.feign.api;

import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 声明 Feign 或 Controller 的内部调用模式；方法声明覆盖类声明。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Inherited
public @interface ServiceCall {
    ServiceCallMode mode() default ServiceCallMode.USER;
    /** 服务端要求调用方具备的服务权限；Feign 客户端不将其作为授权声明传递。 */
    String scope() default "";
}
