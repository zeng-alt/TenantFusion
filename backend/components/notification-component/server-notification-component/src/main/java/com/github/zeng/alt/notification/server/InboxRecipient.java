package com.github.zeng.alt.notification.server;

import com.github.zeng.alt.api.exception.BaseException;
import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import io.vavr.control.Option;
import org.springframework.util.StringUtils;

/**
 * 站内信的访问范围。
 *
 * @param tenant 当前租户
 * @param username 登录账号
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record InboxRecipient(String tenant, String username) {
    public static InboxRecipient current() {
        final String tenant = TenantContextHolder.getTenantId();
        return Option.of(UserContextHolder.getSecurityUser())
                .filter(user -> StringUtils.hasText(tenant) && tenant.equals(user.getTenant()))
                .filter(user -> StringUtils.hasText(user.getUsername()))
                .map(user -> new InboxRecipient(tenant, user.getUsername()))
                .getOrElseThrow(() -> new BaseException("请使用当前租户的账号查看消息"));
    }
}
