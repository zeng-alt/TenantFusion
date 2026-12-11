package com.github.zeng.alt.admin.query.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/**
 * 当前租户的 ABAC 权限目录查询。
 *
 * @param serviceId 服务筛选，空值表示全部服务
 * @param keyword 权限名称或编码
 * @param pageNo 从 1 开始的页码
 * @param pageSize 每页条数
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record AbacPermissionCatalogQuery(
        @Size(max = 100) String serviceId,
        @Size(max = 256) String keyword,
        @Min(1) int pageNo,
        @Min(1) @Max(100) int pageSize
) {
}
