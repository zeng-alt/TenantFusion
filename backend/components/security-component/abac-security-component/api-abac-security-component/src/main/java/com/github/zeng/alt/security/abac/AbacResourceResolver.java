package com.github.zeng.alt.security.abac;

import java.util.Map;

/**
 * 资源解析 SPI（宿主实现并注册为 Spring bean，在 {@link AbacAuthorize#resources()} 显式声明）。
 * 从方法上下文解析可信资源，多个解析器结果按声明顺序合并（后者覆盖同名键）。
 * 属性由服务端可信数据源解析，供表达式读取。不得返回 null。
 *
 * @param <T> 由 {@link AbacResourceType} 声明的 record 或已有的资源属性 Map
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public interface AbacResourceResolver<T> {
    T resolve(AbacMethodContext context);
    /** Map 解析器可声明编辑器可用的资源字段；record 解析器从声明类型生成字段。 */
    default Map<String, Class<?>> attributes() { return Map.of(); }
}
