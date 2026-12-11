package com.github.zeng.alt.admin.domain.command;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 移动同一方法权限和授权阶段内的一条策略。
 *
 * @param serviceId 权限所属服务
 * @param permission 方法权限编码
 * @param preAuth 授权阶段
 * @param position 从 1 开始的目标位置
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record AbacPolicyOrderCmd(
        @NotBlank @Size(max = 100) String serviceId,
        @NotBlank @Size(max = 128) String permission,
        @NotNull Boolean preAuth,
        @Min(1) int position
) {
}
