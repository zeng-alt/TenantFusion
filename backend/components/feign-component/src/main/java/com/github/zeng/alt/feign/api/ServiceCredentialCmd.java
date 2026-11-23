package com.github.zeng.alt.feign.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.util.Map;
import java.util.Set;

/**
 * 平台登记新的服务身份，由服务端生成凭据。
 *
 * @param serviceId 服务名
 * @param scopes 接口权限，可为空集合
 * @param resources 资源范围，可为空 Map
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record ServiceCredentialCmd(
    @NotBlank @Pattern(regexp = "[a-zA-Z0-9][a-zA-Z0-9._-]{0,127}") String serviceId,
    @NotNull Set<@NotBlank String> scopes,
    @NotNull Map<@NotBlank String, @NotNull Set<@NotBlank String>> resources
) {
}
