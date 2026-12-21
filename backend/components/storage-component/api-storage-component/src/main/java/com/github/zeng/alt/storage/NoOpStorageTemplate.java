package com.github.zeng.alt.storage;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

/**
 * 默认模板将键操作交给已装配的字符串存储。
 * 当未配置任何缓存实现时作为默认 fallback
 *
 * @author zengJiaJun
 * @since 2026年06月04日
 * @version 1.0
 */
public class NoOpStorageTemplate implements StorageTemplate {

    private final CacheStringOperations stringOps;
    private final CacheListOperations listOps;
    private final CacheHashOperations hashOps;
    private final CacheZSetOperations zSetOps;


    public NoOpStorageTemplate(
            CacheStringOperations cacheStringOperations,
            CacheListOperations cacheListOperations,
            CacheHashOperations cacheHashOperations,
            CacheZSetOperations cacheZSetOperations
    ) {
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
