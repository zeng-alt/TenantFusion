package com.github.zeng.alt.feign.api;

import java.time.Instant;

/**
 * 首次 JWT 认证通过后记录的会话证明，不包含原始 JWT。
 *
 * @param cacheKey 可撤销的登录会话缓存键
 * @param expiresAt 原访问令牌的到期时间
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record VerifiedUserSession(
    String cacheKey,
    Instant expiresAt
) {
}
