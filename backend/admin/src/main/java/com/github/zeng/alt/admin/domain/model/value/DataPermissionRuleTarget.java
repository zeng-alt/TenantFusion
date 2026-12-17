package com.github.zeng.alt.admin.domain.model.value;

/**
 * 规则所绑定的数据资源和角色。
 *
 * @param permissionId 数据资源的标识
 * @param serviceId 所属服务
 * @param resource 数据资源编码
 * @param roleCode 角色编码
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record DataPermissionRuleTarget(Long permissionId, String serviceId, String resource, String roleCode) {
}
