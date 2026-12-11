package com.github.zeng.alt.security.jwt;

import com.github.zeng.alt.storage.StorageTemplate;
import lombok.RequiredArgsConstructor;

import java.time.Duration;

/**
 * @author zengJiaJun
 * @since 2026年07月25日
 * @version 1.0
 */
@RequiredArgsConstructor
public class JwtStorage {

    private final JwtProperties jwtProperties;
    private final StorageTemplate storageTemplate;

    /** 登记访问会话，缓存 TTL 与 Access Token 的配置有效期一致。 */
    public <T> void setAccessToken(String key, T value) {
        storageTemplate.opsForString().set(key, value, Duration.ofSeconds(jwtProperties.getExpiration()));
    }

    /** 登记刷新会话，缓存 TTL 使用记住我的有效期配置。 */
    public <T> void setRefreshToken(String key, T value) {
        storageTemplate.opsForString().set(key, value, Duration.ofSeconds(jwtProperties.getRememberMeExpiration()));
    }

    /** 检查会话键是否仍存在。调用方负责校验 JWT 的签名和时间声明。 */
    public boolean hasToken(String key) {
        return storageTemplate.opsForString().hasKey(key);
    }


    public void removeToken(String key) {
        storageTemplate.opsForString().delete(key);
    }


    /** 在用户会话键前缀后追加 {@code :*} 批量撤销，返回删除的键数量。 */
    public long removeAllToken(String key) {
        return storageTemplate.opsForString().deleteByPattern(key + ":*");
    }

}
