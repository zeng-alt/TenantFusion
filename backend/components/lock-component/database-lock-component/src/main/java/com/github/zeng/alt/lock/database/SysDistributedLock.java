package com.github.zeng.alt.lock.database;

import com.github.zeng.alt.domain.base.BaseEntity;

import java.time.LocalDateTime;

/**
 * sys_distributed_lock 表实体
 *
 * @deprecated 仅保留旧版 Java 类型。数据库表以 lock_name 为主键，没有自增 ID 或审计列，
 * 实际读写统一由 {@link DatabaseLockRepository} 完成。
 */
@Deprecated
public class SysDistributedLock extends BaseEntity<Long> {

    private Long id;

    /**
     * 锁名称（唯一键）
     */
    private String lockName;

    /**
     * 当前持有锁的实例ID
     */
    private String instanceId;

    /**
     * 加锁时间
     */
    private LocalDateTime lockedAt;

    /**
     * 过期时间（允许为空：表示永不过期锁）
     */
    private LocalDateTime expireAt;

    public SysDistributedLock() {
    }

    public Long getId() {
        return id;
    }

    public String getLockName() {
        return lockName;
    }

    public void setLockName(String lockName) {
        this.lockName = lockName;
    }

    public String getInstanceId() {
        return instanceId;
    }

    public void setInstanceId(String instanceId) {
        this.instanceId = instanceId;
    }

    public LocalDateTime getLockedAt() {
        return lockedAt;
    }

    public void setLockedAt(LocalDateTime lockedAt) {
        this.lockedAt = lockedAt;
    }

    public LocalDateTime getExpireAt() {
        return expireAt;
    }

    public void setExpireAt(LocalDateTime expireAt) {
        this.expireAt = expireAt;
    }
}