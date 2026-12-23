package com.github.zeng.alt.security.api;

import io.vavr.control.Option;
import org.springframework.security.core.AuthenticationException;

/**
 * 密码登录规则。按 Spring 的 {@code @Order} 顺序检查，首个拒绝会终止认证。
 * 通过检查只代表继续执行，最终仍须由 Spring Security 验证密码。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@FunctionalInterface
public interface PasswordLoginHandler {

    /** 返回拒绝原因，或用 {@link Option#none()} 继续下一条规则。 */
    Option<AuthenticationException> check(PasswordLoginQuery account);

    /** 只有实际密码比对失败才通知，规则拒绝和用户不存在不会触发。 */
    default void onBadCredentials(PasswordLoginQuery account) {
    }

    /** 密码认证及账号状态检查全部通过后通知。 */
    default void onSuccess(PasswordLoginQuery account) {
    }
}
