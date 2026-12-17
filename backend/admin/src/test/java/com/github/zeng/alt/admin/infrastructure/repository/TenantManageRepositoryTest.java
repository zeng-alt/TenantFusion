package com.github.zeng.alt.admin.infrastructure.repository;

import com.github.zeng.alt.admin.domain.command.TenantCreateCmd;
import com.github.zeng.alt.admin.domain.command.TenantUpdateCmd;
import com.github.zeng.alt.admin.domain.port.query.TenantPageQuery;
import com.github.zeng.alt.admin.infrastructure.tenantstore.TenantStoreTestHelper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 租户元数据管理持久化、过滤及软删除行为。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class TenantManageRepositoryTest {
    private JdbcTemplate jdbc;
    private TenantManageRepository repository;

    @BeforeEach
    void setUp() {
        jdbc = new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:tenant_manage;DB_CLOSE_DELAY=-1", "sa", ""));
        TenantStoreTestHelper.initialize(jdbc.getDataSource());
        repository = new TenantManageRepository(jdbc);
    }

    @Test
    void persistsRowIsolationAndSupportsSearchStatusAndPagination() {
        repository.create(TenantStoreTestHelper.createCommand("t001", "第一租户", true), TenantStoreTestHelper.selection(), "admin");
        repository.create(TenantStoreTestHelper.createCommand("t002", "第二租户", false), TenantStoreTestHelper.selection(), "admin");
        final var enabled = repository.page("第一", true, 1, 20);
        assertThat(enabled.getTotalElements()).isEqualTo(1);
        assertThat(enabled.getContent().getFirst().tenantId()).isEqualTo("t001");
        assertThat(enabled.getContent().getFirst().isolationMode()).isEqualTo("ROW");
        assertThat(enabled.getContent().getFirst().rowIsolated()).isTrue();
        assertThat(repository.page("T00", null, 2, 1).getContent()).hasSize(1);
        assertThat(repository.page("", false, 1, 20).getContent().getFirst().tenantId()).isEqualTo("t002");
        assertThat(repository.page(new TenantPageQuery("", null, "missing", 1, 20)).getTotalElements()).isZero();
        assertThat(repository.page(new TenantPageQuery("", null, "primary", 1, 20)).getTotalElements()).isEqualTo(2);
    }

    @Test
    void preservesRoutingWhenUpdatingAndRetainsDeletedIdentifiers() {
        repository.create(TenantStoreTestHelper.createCommand("t001", "租户", true), TenantStoreTestHelper.selection(), "admin");
        jdbc.update("UPDATE main_tenant SET isolation_mode='SCHEMA', schema_name='existing_schema' WHERE tenant_id='t001'");
        final var updated = repository.update("t001", new TenantUpdateCmd("修改名称", false), "admin");
        assertThat(updated.tenantName()).isEqualTo("修改名称");
        assertThat(updated.schemaName()).isEqualTo("existing_schema");
        assertThat(updated.enabled()).isFalse();
        repository.delete("t001", "admin");
        assertThat(repository.findById("t001").isEmpty()).isTrue();
        assertThat(repository.page("", null, 1, 20).getTotalElements()).isZero();
        assertThat(repository.exists("t001")).isTrue();
        assertThat(jdbc.queryForObject("SELECT is_deleted FROM main_tenant WHERE tenant_id='t001'", Boolean.class)).isTrue();
    }
}
