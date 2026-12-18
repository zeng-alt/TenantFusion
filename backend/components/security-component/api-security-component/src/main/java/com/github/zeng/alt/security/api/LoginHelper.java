package com.github.zeng.alt.security.api;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 登录认证助手，抽象不同认证方式的登录、登出等操作.
 * <p>
 * 每种认证方式（JWT、Cookie 等）提供一个实现，通过 {@link LoginHelperFactory} 按名称获取。
 *
 * @author zengJiaJun
 * @version 1.0
 * @since 2024年10月07日
 */
public interface LoginHelper {

    /**
     * 认证方式名称，如 {@code "jwt"}、{@code "cookie"}.
     */
    String name();

    /**
     * 用户登录.
     *
     * @param username 用户名
     * @param password 密码
     * @return 登录结果，包含认证用户及各方式特有属性
     */
    LoginResponse login(String username, String password);


    /** 未提供凭证重签能力的实现必须明确拒绝，不能返回空结果。 */
    default LoginResponse reset(SecurityUser user, boolean rememberMe) {
        throw new UnsupportedOperationException(name() + " does not support credential reset");
    }

    default LoginResponse reset(SecurityUser user, boolean rememberMe, HttpServletRequest request, HttpServletResponse response) {
        return reset(user, rememberMe);
    }

    /**
     * 用户登录（支持记住我）.
     * <p>
     * 默认实现直接委托给 {@link #login(String, String)}，
     * 实现类可覆盖此方法以支持 rememberMe 逻辑。
     *
     * @param username   用户名
     * @param password   密码
     * @param rememberMe 是否启用记住我（发放 refreshToken）
     * @return 登录结果
     */
    default LoginResponse login(String username, String password, boolean rememberMe) {
        return login(username, password);
    }

    /**
     * 登出当前请求对应的用户.
     *
     * @param request HttpServletRequest，用于提取凭证
     */
    void logout(HttpServletRequest request);

    default void logout(long id) {
        logout(String.valueOf(id));
    }

    /** 使用户的旧身份快照失效。支持续签的实现保留刷新凭证，其他实现撤销会话。 */
    default void invalidateIdentity(String id) {
        logout(id);
    }

    /** 撤销用户全部凭证；实现不支持时明确失败，避免调用方误认为已撤销。 */
    default void logout(String id) {
        throw new UnsupportedOperationException(name() + " does not support user-wide logout");
    }

    /**
     * 获取当前已登录用户.
     *
     * @return SecurityUser 或 null（未登录）
     */
    SecurityUser getCurrentUser();
}
