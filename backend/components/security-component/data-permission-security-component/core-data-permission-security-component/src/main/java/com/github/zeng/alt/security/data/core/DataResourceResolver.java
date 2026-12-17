package com.github.zeng.alt.security.data.core;

import com.github.zeng.alt.security.data.annotation.DataResource;

/**
 * 为本地目录、远程声明和 JPA 映射解析同一个资源编码。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public final class DataResourceResolver {
    private DataResourceResolver() {
    }

    /** 资源必须显式声明稳定编码，构建权限清单时即拒绝缺失或空白的声明。 */
    public static DataResource require(Class<?> type) {
        final DataResource resource = type.getAnnotation(DataResource.class);
        if (resource == null || resource.value().isBlank()) {
            throw new IllegalArgumentException("Missing @DataResource code on " + type.getName());
        }
        return resource;
    }
}
