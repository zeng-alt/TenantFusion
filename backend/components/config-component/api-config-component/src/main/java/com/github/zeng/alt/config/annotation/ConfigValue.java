package com.github.zeng.alt.config.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 为 Spring Bean 的非 final、非 static 实例字段绑定标量或 JSON 配置，配置变化后自动刷新。
 * 缺失时使用声明的默认值，格式错误会阻止实例创建。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
public @interface ConfigValue {
    String NO_DEFAULT = "__CONFIG_NO_DEFAULT_VALUE__";

    /** 实际配置键，或 ${key:默认值} 形式的占位符；占位符只读取当前分组的业务配置。 */
    String value();

    /** 空分组继承所在 ConfigBean 的分组；普通 Bean 使用客户端默认分组。 */
    String group() default "";

    /** 实际键写法的缺失默认值；占位符写法直接在表达式内声明默认值。 */
    String defaultValue() default NO_DEFAULT;
}
