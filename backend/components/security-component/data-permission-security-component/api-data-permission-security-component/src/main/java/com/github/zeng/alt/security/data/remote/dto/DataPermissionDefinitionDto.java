package com.github.zeng.alt.security.data.remote.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 业务服务发布到管理端的数据资源定义。
 *
 * @param code 权限目录编码，与 resource 相同
 * @param name 界面显示名称
 * @param resource 数据资源编码
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record DataPermissionDefinitionDto(
    @NotBlank @Pattern(regexp = "[a-zA-Z0-9_][a-zA-Z0-9_.:-]{0,127}") String code,
    @NotBlank @Size(max = 255) String name,
    @NotBlank @Size(max = 64) String resource
) {
}
