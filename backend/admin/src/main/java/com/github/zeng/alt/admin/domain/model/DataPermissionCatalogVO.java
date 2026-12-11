package com.github.zeng.alt.admin.domain.model;

/**
 * 权限目录中的查询权限。
 *
 * @param code 权限编码
 * @param name 权限名称
 * @param resource 数据资源编码
 * @param serviceId 所属服务
 * @param enabled 权限是否仍在服务中登记并启用
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record DataPermissionCatalogVO(
    String code,
    String name,
    String resource,
    String serviceId,
    boolean enabled
) {
}
