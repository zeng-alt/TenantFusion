package com.github.zeng.alt.admin.infrastructure.tenantstore;

import com.github.zeng.alt.admin.infrastructure.repository.TenantManageRepository;
import com.github.zeng.alt.admin.infrastructure.repository.TenantDataSourceRepository;
import com.github.zeng.alt.admin.domain.command.TenantCreateCmd;
import com.github.zeng.alt.admin.domain.command.TenantUpdateCmd;
import com.github.zeng.alt.admin.domain.port.query.TenantVO;
import com.github.zeng.alt.admin.domain.command.TenantDataSourceCmd;
import com.github.zeng.alt.admin.domain.port.query.TenantDataSourceVO;
import com.github.zeng.alt.tenant.core.TenantProperties;
import com.github.zeng.alt.tenant.local.LocalTenantStoreAutoConfiguration;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;

/**
 * 将管理写入和事务明确绑定到独立租户库，保留业务库默认事务管理器。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(TenantManagementProperties.class)
@RegisterReflectionForBinding({TenantCreateCmd.class, TenantUpdateCmd.class, TenantVO.class,
        TenantDataSourceCmd.class, TenantDataSourceVO.class})
public class TenantManagementConfiguration {
    @Bean
    @ConfigurationProperties(prefix = "spring.datasource")
    public TenantProperties.DataSourceConfig tenantPrimaryConnectionProperties() {
        return new TenantProperties.DataSourceConfig();
    }

    @Bean
    public TenantDataSourceRepository tenantDataSourceRepository(
            @Qualifier(LocalTenantStoreAutoConfiguration.TENANT_STORE_JDBC_TEMPLATE) JdbcTemplate jdbc
    ) {
        return new TenantDataSourceRepository(jdbc);
    }

    @Bean
    public TenantCredentialTemplate tenantCredentialTemplate(TenantManagementProperties properties) {
        return new TenantCredentialTemplate(properties.getCredentialKeyFile());
    }

    @Bean
    public TenantConnectionTemplate tenantConnectionTemplate(
            TenantDataSourceRepository repository,
            TenantCredentialTemplate credentials,
            @Qualifier("tenantPrimaryConnectionProperties") TenantProperties.DataSourceConfig primary,
            TenantProperties properties
    ) {
        return new TenantConnectionTemplate(repository, credentials, primary, properties);
    }

    @Bean
    @ConditionalOnProperty(prefix = "alt.tenant.management", name = "sync-configured-sources", matchIfMissing = true)
    public TenantDataSourceInitializer tenantDataSourceInitializer(
            TenantDataSourceRepository repository,
            @Qualifier("tenantPrimaryConnectionProperties") TenantProperties.DataSourceConfig primary,
            TenantProperties properties
    ) {
        return new TenantDataSourceInitializer(repository, primary, properties);
    }

    @Bean
    public static BeanFactoryPostProcessor tenantDataSourceOrdering() {
        return factory -> {
            if (!factory.containsBeanDefinition("tenantDataSourceInitializer")) {
                return;
            }
            if (factory.containsBeanDefinition("tenantStoreMigrationRunner")) {
                factory.getBeanDefinition("tenantDataSourceInitializer").setDependsOn("tenantStoreMigrationRunner");
            }
            if (factory.containsBeanDefinition("tenantLiquibaseRunner")) {
                final var definition = factory.getBeanDefinition("tenantLiquibaseRunner");
                final var dependencies = new java.util.ArrayList<>(java.util.Arrays.asList(
                        definition.getDependsOn() == null ? new String[0] : definition.getDependsOn()
                ));
                dependencies.add("tenantDataSourceInitializer");
                definition.setDependsOn(dependencies.toArray(String[]::new));
            }
        };
    }
    @Bean
    public TenantManageRepository tenantManageRepository(
            @Qualifier(LocalTenantStoreAutoConfiguration.TENANT_STORE_JDBC_TEMPLATE) JdbcTemplate jdbc
    ) {
        return new TenantManageRepository(jdbc);
    }

    @Bean(defaultCandidate = false)
    public DataSourceTransactionManager tenantManageTransactionManager(
            @Qualifier(LocalTenantStoreAutoConfiguration.TENANT_STORE_DATA_SOURCE) DataSource dataSource
    ) {
        return new DataSourceTransactionManager(dataSource);
    }
}
