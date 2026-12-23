package com.github.zeng.alt.security.core.web.config;

import com.github.zeng.alt.security.api.PasswordLoginHandler;
import com.github.zeng.alt.security.api.PasswordLoginQuery;
import com.github.zeng.alt.security.core.properties.PasswordLockoutProperties;
import com.github.zeng.alt.storage.CacheStringOperations;
import io.vavr.control.Option;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.AuthenticationException;

/**
 * 错误次数随成功登录或锁定清零。锁定标记单独过期，重试不续期。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RequiredArgsConstructor
final class PasswordLockoutHandler implements PasswordLoginHandler {

    private static final String LOCKED = "密码连续输错，账号已锁定，请稍后再试";
    private static final String FAILURES_KEY = "security:password:failures:";
    private static final String LOCK_KEY = "security:password:locked:";

    private final CacheStringOperations cache;
    private final PasswordLockoutProperties properties;

    @Override
    public Option<AuthenticationException> check(PasswordLoginQuery account) {
        return cache.hasKey(LOCK_KEY + key(account)) ? Option.of(new LockedException(LOCKED)) : Option.none();
    }

    @Override
    public void onBadCredentials(PasswordLoginQuery account) {
        final String suffix = key(account);
        if (cache.increment(FAILURES_KEY + suffix) < properties.maxFailures()) {
            return;
        }
        cache.setIfAbsent(LOCK_KEY + suffix, true, properties.duration());
        cache.delete(FAILURES_KEY + suffix);
        throw new LockedException(LOCKED);
    }

    @Override
    public void onSuccess(PasswordLoginQuery account) {
        cache.delete(FAILURES_KEY + key(account));
    }

    private String key(PasswordLoginQuery account) {
        return account.tenantId().length() + ":" + account.tenantId() + ":" + account.username();
    }
}
