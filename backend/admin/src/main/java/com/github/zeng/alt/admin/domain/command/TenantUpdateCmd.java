package com.github.zeng.alt.admin.domain.command;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 更新租户基础资料，不改变既有隔离路由。
 *
 * @param tenantName 租户名称
 * @param enabled 是否启用
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record TenantUpdateCmd(
    @NotBlank @Size(max = 255) String tenantName,
    @NotNull Boolean enabled
) {
}
