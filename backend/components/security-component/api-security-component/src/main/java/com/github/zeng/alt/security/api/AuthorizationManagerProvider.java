package com.github.zeng.alt.security.api;

import org.springframework.security.authorization.AuthorizationManager;

/**
 * @author zengJiaJun
 * @version 1.0
 * @crateTime 2024年12月26日 21:58
 */
public interface AuthorizationManagerProvider<T> {

    AuthorizationManager<T> get();

    /** 扩展身份通道不替代宿主的默认用户认证规则；已有提供者仍默认替代。 */
    default boolean supplemental() {
        return false;
    }
}
