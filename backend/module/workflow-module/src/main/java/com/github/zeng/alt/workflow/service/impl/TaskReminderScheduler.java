package com.github.zeng.alt.workflow.service.impl;

import com.github.zeng.alt.tenant.api.TenantContextHolder;
import com.github.zeng.alt.tenant.api.TenantMetadata;
import com.github.zeng.alt.tenant.api.TenantMetadataProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 每个租户在建立事务前设置路由，避免跨租户读取。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "alt.workflow.reminders", name = "enabled", matchIfMissing = true)
public class TaskReminderScheduler {
    private final ObjectProvider<TenantMetadataProvider> tenants;
    private final TaskReminderService reminders;

    @Scheduled(initialDelayString = "${alt.workflow.reminders.delay:30s}",
            fixedDelayString = "${alt.workflow.reminders.delay:30s}")
    public void inspect() {
        tenants.orderedStream().flatMap(source -> source.findAll().stream()).filter(TenantMetadata::enabled)
                .map(TenantMetadata::tenantId).distinct().forEach(this::inspect);
    }

    private void inspect(String tenant) {
        try {
            TenantContextHolder.switchTenant(tenant);
            int page = 1;
            while (reminders.inspect(page)) {
                page++;
            }
        } catch (RuntimeException error) {
            log.warn("工作流任务提醒检查失败 tenant={}", tenant, error);
        } finally {
            TenantContextHolder.clear();
        }
    }
}
