package com.github.zeng.alt.feign.api;

import java.util.Map;
import java.util.Set;

/**
 * 平台展示的服务身份，不包含凭据及摘要。
 *
 * @param serviceId 服务名
 * @param enabled 是否启用
 * @param scopes 接口权限
 * @param resources 资源范围
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record ServiceCredentialVO(
    String serviceId,
    boolean enabled,
    Set<String> scopes,
    Map<String, Set<String>> resources
) {
}
