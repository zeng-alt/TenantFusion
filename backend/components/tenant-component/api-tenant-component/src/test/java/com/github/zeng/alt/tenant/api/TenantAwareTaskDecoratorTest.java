package com.github.zeng.alt.tenant.api;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * TenantAwareTaskDecorator 行为回归测试。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class TenantAwareTaskDecoratorTest {
    @Test
    void switchesWithoutStaleRoutingAndRestoresOuterScope() {
        final var routing = TenantRouting.none("a");
        TenantContextHolder.setTenantId("a");
        TenantContextHolder.setRouting(routing);
        TenantContextHolder.setDatabase("db");
        TenantContextHolder.setSchema("s");
        try {
            new TenantAwareTaskDecorator().decorate(() -> {
                TenantContextHolder.switchTenant("b");
                assertThat(TenantContextHolder.getRouting()).isNull();
                assertThat(TenantContextHolder.getDatabase()).isNull();
                assertThat(TenantContextHolder.getSchema()).isNull();
            }).run();
            assertThat(TenantContextHolder.getRouting()).isSameAs(routing);
            assertThat(TenantContextHolder.getTenantId()).isEqualTo("a");
            assertThat(TenantContextHolder.getDatabase()).isEqualTo("db");
            assertThat(TenantContextHolder.getSchema()).isEqualTo("s");
        } finally {
            TenantContextHolder.clear();
        }
    }
}
