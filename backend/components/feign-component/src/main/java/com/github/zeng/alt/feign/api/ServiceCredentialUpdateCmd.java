package com.github.zeng.alt.feign.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.Map;
import java.util.Set;

/**
 * 平台更新服务状态与授权，不修改服务凭据。
 *
 * @param enabled 是否启用
 * @param scopes 接口权限
 * @param resources 资源范围
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record ServiceCredentialUpdateCmd(
    boolean enabled,
    @NotNull Set<@NotBlank String> scopes,
    @NotNull Map<@NotBlank String, @NotNull Set<@NotBlank String>> resources
) {
}
