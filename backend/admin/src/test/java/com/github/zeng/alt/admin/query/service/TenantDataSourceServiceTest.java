package com.github.zeng.alt.admin.query.service;

import com.github.zeng.alt.admin.infrastructure.repository.TenantDataSourceRepository;
import com.github.zeng.alt.admin.infrastructure.repository.TenantManageRepository;
import com.github.zeng.alt.admin.infrastructure.tenantstore.PlatformTenantHelper;
import com.github.zeng.alt.admin.infrastructure.tenantstore.TenantConnectionTemplate;
import com.github.zeng.alt.admin.infrastructure.tenantstore.TenantCredentialTemplate;
import com.github.zeng.alt.admin.infrastructure.tenantstore.TenantStoreTestHelper;
import com.github.zeng.alt.admin.domain.command.TenantCreateCmd;
import com.github.zeng.alt.admin.domain.command.TenantDataSourceCmd;
import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.tenant.core.TenantProperties;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 数据源保存、密码不回传、连接测试和已绑定连接保护。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class TenantDataSourceServiceTest {
    @TempDir
    Path directory;
    private TenantDataSourceRepository repository;
    private TenantDataSourceServiceImpl service;
    private TenantCredentialTemplate credentials;
    private TenantConnectionTemplate connections;
    private JdbcTemplate jdbc;

    @BeforeEach
    void setUp() {
        jdbc = new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:source_service;DB_CLOSE_DELAY=-1", "sa", ""));
        TenantStoreTestHelper.initialize(jdbc.getDataSource());
        repository = new TenantDataSourceRepository(jdbc);
        credentials = new TenantCredentialTemplate(directory.resolve("key"));
        connections = new TenantConnectionTemplate(
                repository,
                credentials,
                new TenantProperties.DataSourceConfig(),
                new TenantProperties()
        );
        service = new TenantDataSourceServiceImpl(repository, credentials, connections, new PlatformTenantHelper());
        authenticate("master", "1");
    }

    @AfterEach
    void clearContext() {
        UserContextHolder.clear();
    }

    @Test
    void storesEncryptedPasswordAndRetainsItWhenEditPasswordIsBlank() {
        final var created = service.create(command("连接 A", "secret-value")).get();
        final var stored = repository.findById(created.sourceId()).get();
        assertThat(stored.passwordCipher()).doesNotContain("secret-value");
        assertThat(credentials.decrypt(stored.passwordCipher())).isEqualTo("secret-value");
        assertThat(service.test(created.sourceId(), command("连接 A", null)).get()).contains("连接成功");
        assertThat(service.listDatabases(created.sourceId()).get()).containsExactly("SOURCE_SERVICE_TARGET");
        assertThat(service.update(created.sourceId(), command("连接 B", "")).get().sourceName()).isEqualTo("连接 B");
        final String json = JsonMapper.builder().build().writeValueAsString(service.list());
        assertThat(json).doesNotContain("secret-value", "passwordCipher", stored.passwordCipher());
        assertThat(repository.findById(created.sourceId()).get().passwordSet()).isTrue();
    }

    @Test
    void showsBoundTenantsAndLocksConnectionParametersButAllowsRenaming() {
        final var created = service.create(command("连接 A", "secret-value")).get();
        final var selection = connections.getSelection(created.sourceId(), "SOURCE_SERVICE_TARGET").get();
        new TenantManageRepository(jdbc).create(new TenantCreateCmd(
                "source_tenant", "连接下的租户", true, created.sourceId(), "SOURCE_SERVICE_TARGET", "ROW", null
        ), selection, "admin");
        assertThat(service.list().stream().filter(source -> source.sourceId().equals(created.sourceId()))
                .findFirst().orElseThrow().tenantCount()).isEqualTo(1);
        assertThat(service.delete(created.sourceId()).getLeft()).contains("关联租户");
        final var change = new TenantDataSourceCmd("改连接", "H2", "jdbc:h2:mem:other", "sa", null, true);
        assertThat(service.update(created.sourceId(), change).getLeft()).contains("不可修改");
        assertThat(service.update(created.sourceId(), command("新名称", null)).get().sourceName()).isEqualTo("新名称");
    }

    @Test
    void rejectsOtherIdentitiesAndUnsupportedConnectionTypes() {
        authenticate("master", "2");
        assertThatThrownBy(service::list).isInstanceOf(AccessDeniedException.class);
        authenticate("t001", "1");
        assertThatThrownBy(() -> service.create(command("连接", null))).isInstanceOf(AccessDeniedException.class);
        authenticate("master", "1");
        assertThat(service.create(new TenantDataSourceCmd("错误", "PG", "jdbc:h2:mem:bad", "sa", null, true))
                .getLeft()).contains("不匹配");
    }

    private TenantDataSourceCmd command(String name, String password) {
        return new TenantDataSourceCmd(name, "H2", "jdbc:h2:mem:source_service_target;DB_CLOSE_DELAY=-1", "sa", password, true);
    }

    private void authenticate(String tenant, String id) {
        final var user = SecurityUser.builder().id(id).username("admin").tenant(tenant).build();
        UserContextHolder.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(user, null, List.of()));
    }
}
