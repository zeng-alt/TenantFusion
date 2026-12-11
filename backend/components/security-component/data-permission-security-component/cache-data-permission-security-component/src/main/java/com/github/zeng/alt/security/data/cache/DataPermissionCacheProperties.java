package com.github.zeng.alt.security.data.cache;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * 数据权限缓存配置。
 *
 * @param ttl 定义与角色规则的缓存有效期
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@ConfigurationProperties("security.data-permission.cache")
public record DataPermissionCacheProperties(@DefaultValue("5m") Duration ttl) {
    public DataPermissionCacheProperties {
        if (ttl.isZero() || ttl.isNegative()) {
            throw new IllegalArgumentException("数据权限缓存有效期必须大于零");
        }
    }
}
