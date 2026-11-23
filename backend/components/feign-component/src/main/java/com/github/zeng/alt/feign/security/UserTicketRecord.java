package com.github.zeng.alt.feign.security;

import java.time.Instant;

/**
 * 平台服务信任域内的短期委托上下文，接收方仍须通过服务认证与接口授权。
 *
 * @param user 已验证的用户身份
 * @param activeTenant 当前工作租户
 * @param sessionKey 原始登录会话键
 * @param expiresAt 票据到期时间
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record UserTicketRecord(
    UserIdentity user,
    String activeTenant,
    String sessionKey,
    Instant expiresAt
) {
}
