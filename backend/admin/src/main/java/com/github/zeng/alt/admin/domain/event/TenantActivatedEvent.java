package com.github.zeng.alt.admin.domain.event;

/**
 * 租户首次启用或重新启用，提交后需要补齐授权目录。
 *
 * @param tenantId 已启用租户标识
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record TenantActivatedEvent(String tenantId) {
}
