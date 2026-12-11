package com.github.zeng.alt.admin.domain.model;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/**
 * 当前租户的数据权限目录查询。
 *
 * @param serviceId 所属服务，空值表示全部服务
 * @param keyword 权限名称或编码
 * @param pageNo 页码
 * @param pageSize 每页数量
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record DataPermissionCatalogQuery(
    @Size(max = 100) String serviceId,
    @Size(max = 256) String keyword,
    @Min(1) int pageNo,
    @Min(1) @Max(100) int pageSize
) {
}
