package com.github.zeng.alt.lock.database;

import com.github.zeng.alt.lock.executor.AbstractLockExecutor;
import com.github.zeng.alt.lock.model.LockInfo;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * 数据库分布式锁执行器，基于 sys_distributed_lock 表实现
 *
 * @author zengJiaJun
 * @since 2026年06月09日
 * @version 1.0
 */
public class DatabaseLockExecutor extends AbstractLockExecutor<String> {

    private final DatabaseLockRepository repository;

    public DatabaseLockExecutor(JdbcClient jdbcClient) {
        this(new DatabaseLockRepository(jdbcClient));
    }

    DatabaseLockExecutor(DatabaseLockRepository repository) {
        this.repository = repository;
    }

    @Override
    public String acquire(String lockKey, String lockValue, long expire, long acquireTimeout) {
        return repository.acquire(lockKey, expire, acquireTimeout).map(LockInfo::getLockValue).getOrNull();
    }

    @Override
    public boolean releaseLock(String key, String value, String lockInstance) {
        return repository.release(key, lockInstance);
    }
}
