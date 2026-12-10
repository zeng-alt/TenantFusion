package com.github.zeng.alt.admin.infrastructure.security;

import java.util.List;

/**
 * 由当前服务声明的可配置业务权限。
 *
 * @param code 业务权限码
 * @param name 展示名称
 * @param resource 数据资源编码
 * @param methods 使用权限的 Java 方法
 * @param requiresPolicy ABAC 是否要求配置策略
 * @param serviceId 权限所属服务
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record SecurityOperationVO(
    String code,
    String name,
    String resource,
    List<String> methods,
    boolean requiresPolicy,
    String serviceId
) {
}
