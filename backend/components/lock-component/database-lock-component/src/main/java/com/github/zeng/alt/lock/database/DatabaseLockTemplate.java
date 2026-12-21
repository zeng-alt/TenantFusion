package com.github.zeng.alt.lock.database;

import com.github.zeng.alt.lock.api.DistributedLock;
import com.github.zeng.alt.lock.api.LockTemplate;
import com.github.zeng.alt.lock.executor.LockExecutor;
import com.github.zeng.alt.lock.model.LockInfo;
import io.vavr.control.Option;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * 数据库分布式锁模板实现
 * 基于 JdbcClient 和 sys_distributed_lock 表实现跨进程分布式锁
 *
 * @author zengJiaJun
 * @since 2026年06月04日
 * @version 1.0
 */
public class DatabaseLockTemplate implements LockTemplate {

    private final DatabaseLockRepository repository;
    private final ThreadLocal<Map<String, DistributedLock>> namedLocks = ThreadLocal.withInitial(HashMap::new);

    public DatabaseLockTemplate(JdbcClient jdbcClient) {
        this(new DatabaseLockRepository(jdbcClient));
    }

    DatabaseLockTemplate(DatabaseLockRepository repository) {
        this.repository = repository;
    }

    Option<LockInfo> acquire(String key, long leaseMillis, long waitMillis) {
        return repository.acquire(key, leaseMillis, waitMillis);
    }

    boolean isHeld(LockInfo lock) {
        return repository.isLocked(lock.getLockKey(), Option.some(lock.getLockValue()));
    }

    @Override
    public <T> T execute(String lockName, Supplier<T> supplier) {
        final DistributedLock lock = getLock(lockName);
        lock.lock();
        try {
            return supplier.get();
        } finally {
            lock.unlock();
        }
    }

    @Override
    public void execute(String lockName, Runnable runnable) {
        final DistributedLock lock = getLock(lockName);
        lock.lock();
        try {
            runnable.run();
        } finally {
            lock.unlock();
        }
    }

    @Override
    public <T> T execute(String lockName, long waitTime, long leaseTime, TimeUnit unit, Supplier<T> supplier) {
        final DistributedLock lock = getLock(lockName);
        if (lock.tryLock(waitTime, leaseTime, unit)) {
            try {
                return supplier.get();
            } finally {
                lock.unlock();
            }
        }
        return null;
    }

    @Override
    public void execute(String lockName, long waitTime, long leaseTime, TimeUnit unit, Runnable runnable) {
        final DistributedLock lock = getLock(lockName);
        if (lock.tryLock(waitTime, leaseTime, unit)) {
            try {
                runnable.run();
            } finally {
                lock.unlock();
            }
        }
    }

    // ========== 锁管理 ==========

    @Override
    public DistributedLock getLock(String lockName) {
        return new DatabaseDistributedLock(this, lockName);
    }

    @Override
    public DistributedLock getFairLock(String lockName) {
        return getLock(lockName);
    }

    @Override
    public boolean tryLock(String lockName) {
        return tryLock(lockName, 0, TimeUnit.MILLISECONDS);
    }

    @Override
    public boolean tryLock(String lockName, long waitTime, TimeUnit unit) {
        final DistributedLock lock = getLock(lockName);
        if (!lock.tryLock(waitTime, unit)) {
            return false;
        }
        namedLocks.get().put(lockName, lock);
        return true;
    }

    @Override
    public void lock(String lockName) {
        final DistributedLock lock = getLock(lockName);
        lock.lock();
        namedLocks.get().put(lockName, lock);
    }

    @Override
    public void unlock(String lockName) {
        final Map<String, DistributedLock> locks = namedLocks.get();
        Option.of(locks.get(lockName)).peek(DistributedLock::unlock);
        locks.remove(lockName);
        if (locks.isEmpty()) {
            namedLocks.remove();
        }
    }

    @Override
    public boolean isLocked(String lockName) {
        return repository.isLocked(lockName, Option.none());
    }

    @Override
    public LockInfo lock(String key, long expire, long acquireTimeout, Class<? extends LockExecutor> executor) {
        return acquire(key, expire, acquireTimeout).getOrNull();
    }

    @Override
    public boolean releaseLock(LockInfo lockInfo) {
        return lockInfo != null && repository.release(lockInfo.getLockKey(), lockInfo.getLockValue());
    }
}
