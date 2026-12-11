package com.github.zeng.alt.admin.infrastructure.tenantstore;

import com.github.zeng.alt.tenant.local.LocalTenantStoreAutoConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.JdbcTemplateAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证独立租户库不会接管业务组件按类型注入的 JDBC 模板。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class TenantStoreJdbcAutoConfigurationTest {

    @Test
    void keepsTheDefaultJdbcTemplateOnTheBusinessDataSource() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(
                        DataSourceAutoConfiguration.class,
                        JdbcTemplateAutoConfiguration.class,
                        LocalTenantStoreAutoConfiguration.class))
                .withPropertyValues(
                        "spring.datasource.url=jdbc:h2:mem:tenant_store_jdbc_test_main",
                        "spring.datasource.username=sa",
                        "alt.tenant.store.url=jdbc:h2:mem:tenant_store_jdbc_test_metadata",
                        "alt.tenant.store.username=sa")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    final DataSource businessDataSource = context.getBean("dataSource", DataSource.class);
                    final DataSource tenantStoreDataSource = context.getBean(
                            LocalTenantStoreAutoConfiguration.TENANT_STORE_DATA_SOURCE, DataSource.class);
                    assertThat(context.getBean(JdbcTemplate.class).getDataSource()).isSameAs(businessDataSource);
                    assertThat(context.getBean(LocalTenantStoreAutoConfiguration.TENANT_STORE_JDBC_TEMPLATE,
                            JdbcTemplate.class).getDataSource()).isSameAs(tenantStoreDataSource);
                });
    }
}
