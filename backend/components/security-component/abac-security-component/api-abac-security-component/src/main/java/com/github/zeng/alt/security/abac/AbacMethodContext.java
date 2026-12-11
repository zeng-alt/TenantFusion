package com.github.zeng.alt.security.abac;

import io.vavr.control.Option;
import io.vavr.control.Try;
import org.springframework.core.convert.support.DefaultConversionService;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.Objects;

/**
 * 单次方法授权的可信上下文。
 *
 * @param method 被拦截的方法
 * @param targetClass 目标业务类型
 * @param args 本次调用的实参
 * @param paramByName 通过参数声明名和 p0、p1 等位置编码读取同一个实参
 * @param permission 权限码
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record AbacMethodContext(
        Method method,
        Class<?> targetClass,
        Object[] args,
        Map<String, Object> paramByName,
        String permission
) {
    public AbacMethodContext {
        args = args.clone();
        paramByName = java.util.Collections.unmodifiableMap(new java.util.LinkedHashMap<>(paramByName));
    }

    /**
     * 读取方法参数并转换为指定类型，参数缺失、为空或转换失败时抛出异常。
     *
     * @param name 参数声明名或位置编码，例如 id 或 p0
     * @param type 目标类型
     * @param <T> 目标类型
     * @return 转换后的参数
     */
    public <T> T getParameter(String name, Class<T> type) {
        return Option.of(paramByName.get(name))
                .map(value -> convertParameter(name, value, type))
                .getOrElseThrow(() -> new IllegalStateException("缺少 ABAC 方法参数 " + name));
    }

    /**
     * 读取方法参数并转换为指定类型，缺失或为空时返回默认值。
     *
     * @param name 参数声明名或位置编码，例如 id 或 p0
     * @param type 目标类型
     * @param defaultValue 参数缺失或为 null 时使用的非空默认值
     * @param <T> 目标类型
     * @return 转换后的参数或默认值
     * @throws IllegalStateException 参数存在但无法转换为目标类型
     */
    public <T> T getParameter(String name, Class<T> type, T defaultValue) {
        return Option.of(paramByName.get(name))
                .map(value -> convertParameter(name, value, type))
                .getOrElse(() -> Objects.requireNonNull(defaultValue, "ABAC 方法参数默认值不能为空"));
    }

    private <T> T convertParameter(String name, Object value, Class<T> type) {
        return Try.of(() -> Objects.requireNonNull(DefaultConversionService.getSharedInstance().convert(value, type),
                        "参数转换结果为空"))
                .getOrElseThrow(cause ->
                        new IllegalStateException("ABAC 方法参数 " + name + " 无法转换为 " + type.getTypeName(), cause));
    }
}
