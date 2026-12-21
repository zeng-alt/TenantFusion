package com.github.zeng.alt.tenant.api;


import org.springframework.core.task.TaskDecorator;
import org.springframework.lang.NonNull;

/**
 * @author zengJiaJun
 * @version 1.0
 * @crateTime 2024年12月03日 21:19
 */
public class TenantAwareTaskDecorator implements TaskDecorator {

    @Override
    @NonNull
    public Runnable decorate(@NonNull Runnable runnable) {
        final Runnable captured = captureAssignment();
        return () -> {
            final Runnable previous = captureAssignment();
            try {
                captured.run();
                runnable.run();
            } finally {
                previous.run();
            }
        };
    }

    private Runnable captureAssignment() {
        final String tenantId = TenantContextHolder.getTenantId();
        final String database = TenantContextHolder.getDatabase();
        final String schema = TenantContextHolder.getSchema();
        final TenantRouting routing = TenantContextHolder.getRouting();
        return () -> {
            TenantContextHolder.clear();
            if (tenantId != null) {
                TenantContextHolder.setTenantId(tenantId);
            }
            if (database != null) {
                TenantContextHolder.setDatabase(database);
            }
            if (schema != null) {
                TenantContextHolder.setSchema(schema);
            }
            if (routing != null) {
                TenantContextHolder.setRouting(routing);
            }
        };
    }
}
