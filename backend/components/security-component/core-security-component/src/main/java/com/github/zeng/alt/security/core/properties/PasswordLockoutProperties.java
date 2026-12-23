package com.github.zeng.alt.security.core.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.util.Assert;

import java.time.Duration;

/**
 * 连续密码错误的账号锁定策略。
 *
 * @param maxFailures 触发锁定的连续密码错误次数
 * @param duration 从达到阈值开始计算的锁定时长
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@ConfigurationProperties("security.username-login.lockout")
public record PasswordLockoutProperties(
        @DefaultValue("5") int maxFailures,
        @DefaultValue("15m") Duration duration
) {
    public PasswordLockoutProperties {
        Assert.isTrue(maxFailures > 0, "security.username-login.lockout.max-failures 必须大于 0");
        Assert.isTrue(duration.toMillis() > 0, "security.username-login.lockout.duration 必须至少为 1ms");
    }
}
