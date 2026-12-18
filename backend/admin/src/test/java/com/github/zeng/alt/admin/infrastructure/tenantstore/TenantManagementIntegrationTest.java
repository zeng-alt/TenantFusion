package com.github.zeng.alt.admin.infrastructure.tenantstore;

import com.github.zeng.alt.admin.infrastructure.repository.TenantManageRepository;
import com.github.zeng.alt.admin.query.api.TenantManageService;
import com.github.zeng.alt.admin.query.service.TenantManageServiceImpl;
import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.tenant.api.TenantRoutingRegistry;
import com.github.zeng.alt.tenant.core.TenantProperties;
import io.vavr.control.Either;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.MapPropertySource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 双数据源下租户服务写入及回滚使用独立租户库事务。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class TenantManagementIntegrationTest {
    @TempDir
    Path directory;
    @AfterEach
    void clearContext() {
        UserContextHolder.clear();
    }

    @Test
    void bindsWritesAndRollbacksToTenantStoreInsteadOfBusinessDatabase() {
        final var user = SecurityUser.builder().id("1").username("admin").tenant("master").build();
        UserContextHolder.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(user, null, List.of()));
        try (final var context = new AnnotationConfigApplicationContext()) {
            context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("test", Map.of(
                    "alt.tenant.management.sync-configured-sources", "false",
                    "alt.tenant.management.credential-key-file", directory.resolve("key").toString()
            )));
            context.register(TestConfiguration.class);
            context.refresh();
            final var jdbc = context.getBean("tenantStoreJdbcTemplate", JdbcTemplate.class);
            TenantStoreTestHelper.initialize(jdbc.getDataSource());
            final TenantManageService service = context.getBean(TenantManageService.class);
            assertThat(service.create(TenantStoreTestHelper.createCommand("persisted", "已保存", true)).isRight()).isTrue();
            final var transaction = new TransactionTemplate(
                    context.getBean("tenantManageTransactionManager", PlatformTransactionManager.class)
            );
            transaction.executeWithoutResult(status -> {
                assertThat(service.create(TenantStoreTestHelper.createCommand("rolled_back", "回滚", true)).isRight()).isTrue();
                status.setRollbackOnly();
            });
            assertThat(jdbc.queryForList("SELECT tenant_id FROM main_tenant", String.class))
                    .containsExactly("persisted");
            assertThat(context.getBeansOfType(PlatformTransactionManager.class)).hasSize(2);
        }
    }

    @Configuration(proxyBeanMethods = false)
    @EnableTransactionManagement
    @Import(TenantManagementConfiguration.class)
    static class TestConfiguration {
        @Bean
        TenantProperties tenantProperties() {
            return new TenantProperties();
        }
        @Bean
        DataSource tenantStoreDataSource() {
            return new DriverManagerDataSource("jdbc:h2:mem:tenant_transaction;DB_CLOSE_DELAY=-1", "sa", "");
        }

        @Bean
        JdbcTemplate tenantStoreJdbcTemplate(@Qualifier("tenantStoreDataSource") DataSource dataSource) {
            return new JdbcTemplate(dataSource);
        }

        @Bean
        PlatformTransactionManager transactionManager() {
            return new DataSourceTransactionManager(new DriverManagerDataSource("jdbc:h2:mem:business_transaction", "sa", ""));
        }

        @Bean
        TenantManageService tenantManageService(TenantManageRepository repository) {
            final var connections = mock(TenantConnectionTemplate.class);
            final var databases = mock(TenantDatabaseTemplate.class);
            when(connections.getSelection(anyString(), anyString())).thenReturn(Either.right(TenantStoreTestHelper.selection()));
            when(databases.create(any(), any())).thenAnswer(call -> Either.right(call.getArgument(1)));
            return new TenantManageServiceImpl(
                    repository,
                    mock(TenantRoutingRegistry.class),
                    connections,
                    databases,
                    new PlatformTenantHelper(),
                    mock(ApplicationEventPublisher.class)
            );
        }
    }
}
