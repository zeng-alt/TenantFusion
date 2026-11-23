package com.github.zeng.alt.config.jdbc;

import com.github.zeng.alt.config.server.config.ServerConfigAutoConfiguration;
import com.github.zeng.alt.config.storage.ConfigStorageTemplate;
import java.util.Optional;
import javax.sql.DataSource;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceTransactionManagerAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.data.domain.AuditorAware;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * JDBC 配置存储自动装配，自定义存储和已装配的 JPA 存储优先。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@AutoConfiguration(
    before = ServerConfigAutoConfiguration.class,
    after = {DataSourceAutoConfiguration.class, DataSourceTransactionManagerAutoConfiguration.class},
    afterName = "com.github.zeng.alt.config.jpa.JpaConfigAutoConfiguration"
)
@ConditionalOnProperty(prefix = "config.server", name = "enabled", havingValue = "true", matchIfMissing = true)
@ConditionalOnMissingBean(ConfigStorageTemplate.class)
public class JdbcConfigAutoConfiguration {
    @Bean
    @ConditionalOnMissingBean(ConfigStorageTemplate.class)
    public ConfigStorageTemplate configStorageTemplate(
        DataSource source, ObjectProvider<AuditorAware<String>> auditors
    ) {
        return configStorageTemplate(
            source, new DataSourceTransactionManager(source), auditors.getIfAvailable(() -> Optional::empty)
        );
    }

    /** 兼容显式装配；默认 Bean 使用绑定平台数据源的 JDBC 事务管理器。 */
    public ConfigStorageTemplate configStorageTemplate(DataSource source, PlatformTransactionManager transactions) {
        return configStorageTemplate(source, transactions, Optional::empty);
    }

    /** 显式装配时可复用宿主的 Spring Data 审计人提供者。 */
    public ConfigStorageTemplate configStorageTemplate(
        DataSource source, PlatformTransactionManager transactions, AuditorAware<String> auditor
    ) {
        final var jdbc = new JdbcConfigRepositoryHelper(JdbcClient.create(source), auditor);
        return new JdbcConfigStorageTemplate(
            new JdbcConfigAppRepository(jdbc),
            new JdbcConfigEntryRepository(jdbc),
            new TransactionTemplate(transactions),
            new JdbcConfigCategoryRepository(jdbc)
        );
    }
}
