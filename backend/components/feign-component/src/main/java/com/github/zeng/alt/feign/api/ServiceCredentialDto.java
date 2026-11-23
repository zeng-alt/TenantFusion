package com.github.zeng.alt.feign.api;

import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 统一存储中的服务身份与授权快照，凭据只保存摘要。
 *
 * @param serviceId 与 spring.application.name 相同的服务名
 * @param credentialHash 凭据的 SHA-256 摘要
 * @param enabled 服务身份是否启用
 * @param scopes 可调用的接口能力
 * @param resources 允许访问的业务资源范围
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record ServiceCredentialDto(
    String serviceId,
    String credentialHash,
    boolean enabled,
    Set<String> scopes,
    Map<String, Set<String>> resources
) {
    public ServiceCredentialDto {
        scopes = Set.copyOf(scopes);
        resources = resources.entrySet().stream().collect(Collectors.toUnmodifiableMap(
                Map.Entry::getKey, entry -> Set.copyOf(entry.getValue())));
    }
}
