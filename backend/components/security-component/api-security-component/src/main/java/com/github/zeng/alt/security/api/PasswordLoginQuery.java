package com.github.zeng.alt.security.api;

/**
 * 已解析的密码登录账号，不包含凭证。
 *
 * @param tenantId 登录账号所属租户，非租户应用为空字符串
 * @param username 用户服务返回的账号名
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record PasswordLoginQuery(
        String tenantId,
        String username
) {
}
