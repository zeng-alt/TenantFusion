package com.github.zeng.alt.admin.domain.port.query;

import com.fasterxml.jackson.annotation.JsonIgnore;

/**
 * 当前租户可配置的数据资源。
 *
 * @param permissionId 用于批量关联当前页的规则，目录接口不输出该字段
 * @param code 保留的目录编码，与 resource 相同
 * @param name 资源名称
 * @param resource 数据资源编码
 * @param serviceId 所属服务
 * @param enabled 资源是否仍在服务中登记并启用
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record DataPermissionCatalogVO(
    @JsonIgnore Long permissionId,
    String code,
    String name,
    String resource,
    String serviceId,
    boolean enabled
) {
}
