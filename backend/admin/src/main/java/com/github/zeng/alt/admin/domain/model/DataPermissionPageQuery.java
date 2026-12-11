package com.github.zeng.alt.admin.domain.model;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/**
 * 数据权限列表的筛选条件。
 *
 * @param permission 查询权限码，空值表示全部
 * @param roleCode 角色编码，空值表示全部
 * @param pageNo 页码
 * @param pageSize 每页数量
 * @param serviceId 权限所属服务，空值表示全部
 * @param roleKeyword 角色名称或编码，空值表示全部
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record DataPermissionPageQuery(
    @Size(max = 256) String permission,
    @Size(max = 64) String roleCode,
    @Min(1) int pageNo,
    @Min(1) @Max(100) int pageSize,
    @Size(max = 100) String serviceId,
    @Size(max = 128) String roleKeyword
) {
}
