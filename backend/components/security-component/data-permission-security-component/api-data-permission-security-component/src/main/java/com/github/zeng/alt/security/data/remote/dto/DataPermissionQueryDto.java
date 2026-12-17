package com.github.zeng.alt.security.data.remote.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 远程范围查询，实际用户来自内部调用票据。
 *
 * @param tenant 这次数据查询的租户
 * @param resource 客户端的数据资源编码
 * @param permission 沿用内部接口字段，值与 resource 相同
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record DataPermissionQueryDto(
    @NotBlank @Size(max = 64) String tenant,
    @NotBlank @Size(max = 64) String resource,
    @NotBlank @Size(max = 128) String permission
) {
}
