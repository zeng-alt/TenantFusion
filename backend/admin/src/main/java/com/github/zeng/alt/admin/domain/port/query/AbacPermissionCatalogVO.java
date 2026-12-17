package com.github.zeng.alt.admin.domain.port.query;

/**
 * ABAC 权限目录中的服务和方法权限。
 *
 * @param code 方法权限编码
 * @param name 展示名称
 * @param serviceId 所属服务
 * @param editorAvailable 当前工作台是否能解析该服务的方法元数据
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record AbacPermissionCatalogVO(
        String code,
        String name,
        String serviceId,
        boolean editorAvailable
) {
}
