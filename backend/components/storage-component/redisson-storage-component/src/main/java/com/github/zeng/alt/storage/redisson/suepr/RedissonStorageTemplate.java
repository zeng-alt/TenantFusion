package com.github.zeng.alt.storage.redisson.suepr;

import com.github.zeng.alt.storage.*;
import org.redisson.api.*;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

/**
 * Redisson 实现 StorageTemplate
 * 基于 Redisson 分布式对象实现 String、List、Hash、ZSet 操作
 *
 * @author zengJiaJun
 * @since 2026年06月04日
 * @version 1.0
 */
public class RedissonStorageTemplate extends AbstractStorageTemplate {


    private final CacheStringOperations stringOps;
    private final CacheListOperations listOps;
    private final CacheHashOperations hashOps;
    private final CacheZSetOperations zSetOps;

    public RedissonStorageTemplate(
            RedissonClient redissonClient,
            KeyPrefixStrategy keyPrefixStrategy,
            CacheStringOperations cacheStringOperations,
            CacheListOperations cacheListOperations,
            CacheHashOperations cacheHashOperations,
            CacheZSetOperations cacheZSetOperations
    ) {
        super(keyPrefixStrategy);
        this.stringOps = cacheStringOperations;
        this.listOps = cacheListOperations;
        this.hashOps = cacheHashOperations;
        this.zSetOps = cacheZSetOperations;
    }

    @Override
    public CacheStringOperations opsForString() {
        return stringOps;
    }

    @Override
    public CacheListOperations opsForList() {
        return listOps;
    }

    @Override
    public CacheHashOperations opsForHash() {
        return hashOps;
    }

    @Override
    public CacheZSetOperations opsForZSet() {
        return zSetOps;
    }

    @Override
    public Boolean delete(String key) {
        return stringOps.delete(key);
    }

    @Override
    public Boolean hasKey(String key) {
        return stringOps.hasKey(key);
    }

    @Override
    public Boolean expire(String key, long timeout, TimeUnit unit) {
        return stringOps.expire(key, Duration.of(timeout, unit.toChronoUnit()));
    }

    @Override
    public Long getExpire(String key) {
        return stringOps.getExpire(key);
    }
}
