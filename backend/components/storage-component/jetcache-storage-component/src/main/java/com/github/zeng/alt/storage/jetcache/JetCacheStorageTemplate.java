package com.github.zeng.alt.storage.jetcache;

import com.alicp.jetcache.Cache;
import com.github.zeng.alt.storage.*;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

/**
 * JetCache 实现 StorageTemplate
 * JetCache 主要提供 KV 缓存能力，因此：
 * - String 操作基于 JetCache Cache API 实现
 * - List / Hash / ZSet 操作使用 NoOp 空实现（不支持）
 *
 * @author zengJiaJun
 * @since 2026年06月04日
 * @version 1.0
 */
public class JetCacheStorageTemplate extends AbstractStorageTemplate {


    private final CacheStringOperations stringOps;
    private final CacheListOperations listOps;
    private final CacheHashOperations hashOps;
    private final CacheZSetOperations zSetOps;

    public JetCacheStorageTemplate(Cache<String, Object> cache, KeyPrefixStrategy keyPrefixStrategy, CacheStringOperations stringOps) {
        super(keyPrefixStrategy);
        // 使用默认区域缓存，可通过配置文件自定义
        this.stringOps = stringOps;
        this.listOps = new NoOpCacheListOperations();
        this.hashOps = new NoOpCacheHashOperations();
        this.zSetOps = new NoOpCacheZSetOperations();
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
