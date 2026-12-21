package com.github.zeng.alt.lock.database;

import com.github.zeng.alt.lock.api.LockTemplate;
import com.github.zeng.alt.lock.config.LockAutoConfiguration;
import com.github.zeng.alt.lock.executor.LockExecutor;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnSingleCandidate;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.simple.JdbcClient;

import javax.sql.DataSource;

/**
 * 数据库分布式锁自动配置
 * 提供基于 sys_distributed_lock 表的分布式锁模板和执行器
 *
 * @author zengJiaJun
 * @since 2026年06月04日
 * @version 1.0
 */
@AutoConfiguration(before = LockAutoConfiguration.class, after = DataSourceAutoConfiguration.class)
@ConditionalOnSingleCandidate(DataSource.class)
@ConditionalOnClass(JdbcClient.class)
public class DatabaseLockAutoConfiguration {

    @Bean
    DatabaseLockRepository databaseLockRepository(DataSource dataSource) {
        return new DatabaseLockRepository(JdbcClient.create(dataSource));
    }

    @Bean
    @ConditionalOnMissingBean(LockExecutor.class)
    DatabaseLockExecutor databaseLockExecutor(DatabaseLockRepository repository) {
        return new DatabaseLockExecutor(repository);
    }

    @Bean
    @ConditionalOnMissingBean(LockTemplate.class)
    DatabaseLockTemplate databaseLockTemplate(DatabaseLockRepository repository) {
        return new DatabaseLockTemplate(repository);
    }
}
