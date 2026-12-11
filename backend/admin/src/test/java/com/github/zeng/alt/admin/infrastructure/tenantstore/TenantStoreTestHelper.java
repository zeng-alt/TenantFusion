package com.github.zeng.alt.admin.infrastructure.tenantstore;

import com.github.zeng.alt.admin.infrastructure.repository.TenantDataSourceRepository;
import com.github.zeng.alt.tenant.api.TenantConnectionDto;
import com.github.zeng.alt.admin.domain.command.TenantCreateCmd;
import javax.sql.DataSource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

/**
 * 多个租户管理测试复用真实 H2 迁移和连接目录。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public final class TenantStoreTestHelper {
    private TenantStoreTestHelper() {
    }

    public static void initialize(DataSource dataSource) {
        final var jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("DROP ALL OBJECTS");
        new ResourceDatabasePopulator(
                new ClassPathResource("db/changelog/tenant/h2/V0001-2026-10-02-init-tenant-store.sql"),
                new ClassPathResource("db/changelog/tenant/h2/V0005-2026-11-22-tenant-datasources.sql")
        ).execute(dataSource);
        jdbc.update("DELETE FROM main_tenant");
        new TenantDataSourceRepository(jdbc).saveBuiltin(source());
    }

    public static TenantDataSourceDto source() {
        return new TenantDataSourceDto(
                "primary", "主数据源", "H2", "jdbc:h2:mem:business_test;DB_CLOSE_DELAY=-1", "sa", "", false,
                "PRIMARY", null, "BUSINESS_TEST", "builtin", true, 0
        );
    }

    public static TenantConnectionSelectionDto selection() {
        return new TenantConnectionSelectionDto(
                source(), "BUSINESS_TEST", "managed_test",
                new TenantConnectionDto("jdbc:h2:mem:business_test;DB_CLOSE_DELAY=-1", "sa", "", "org.h2.Driver")
        );
    }

    public static TenantCreateCmd createCommand(String id, String name, boolean enabled) {
        return new TenantCreateCmd(
                id,
                name,
                enabled,
                "primary",
                "BUSINESS_TEST",
                "ROW",
                null
        );
    }
}
