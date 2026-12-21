package com.github.zeng.alt.lock.database;

import com.github.zeng.alt.lock.api.DistributedLock;
import com.github.zeng.alt.lock.exception.LockException;
import com.github.zeng.alt.lock.model.LockInfo;
import io.vavr.control.Option;
import lombok.RequiredArgsConstructor;

import java.util.concurrent.TimeUnit;

/**
 * 数据库分布式锁，基于 sys_distributed_lock 表实现
 * 按句柄及持有线程保留加锁凭据，过期句柄无法释放后续租约。
 *
 * @author zengJiaJun
 * @since 2026年06月04日
 * @version 1.0
 */
@RequiredArgsConstructor
public class DatabaseDistributedLock implements DistributedLock {

    private final DatabaseLockTemplate template;
    private final String name;
    private final ThreadLocal<LockInfo> held = new ThreadLocal<>();

    @Override
    public String name() {
        return name;
    }

    @Override
    public boolean tryLock() {
        return tryLock(0, TimeUnit.MILLISECONDS);
    }

    @Override
    public boolean tryLock(long waitTime, TimeUnit unit) {
        return tryLock(waitTime, -1, unit);
    }

    @Override
    public boolean tryLock(long waitTime, long leaseTime, TimeUnit unit) {
        final long lease = leaseTime > 0 ? Math.max(1, unit.toMillis(leaseTime)) : -1;
        return template.acquire(name, lease, unit.toMillis(waitTime)).peek(held::set).isDefined();
    }

    @Override
    public void lock() {
        if (!tryLock(Long.MAX_VALUE, TimeUnit.MILLISECONDS)) {
            throw new LockException("等待数据库锁时被中断");
        }
    }

    @Override
    public void unlock() {
        Option.of(held.get()).peek(template::releaseLock);
        held.remove();
    }

    @Override
    public boolean isHeldByCurrentThread() {
        return Option.of(held.get()).exists(template::isHeld);
    }

    @Override
    public boolean isLocked() {
        return template.isLocked(name);
    }
}
