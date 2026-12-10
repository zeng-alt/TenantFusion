package com.github.zeng.alt.feign.security;

import com.github.zeng.alt.feign.api.ServiceCallMode;
import io.vavr.control.Option;
import jakarta.servlet.http.HttpServletRequest;
import java.util.function.Function;
import org.springframework.security.web.util.matcher.RequestMatcher;

/**
 * 内部接口允许的调用模式与 SERVICE 租户上下文。
 *
 * @param matcher HTTP 方法及路径匹配器
 * @param mode 允许的调用模式
 * @param tenant SERVICE 调用需要建立的数据租户
 * @param authorizeUser 此端点是否自行处理委托用户的业务授权
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record ServiceCallRule(
    RequestMatcher matcher,
    ServiceCallMode mode,
    Function<HttpServletRequest, Option<String>> tenant,
    boolean authorizeUser
) {
    public ServiceCallRule(RequestMatcher matcher, ServiceCallMode mode) {
        this(matcher, mode, request -> Option.none());
    }

    public ServiceCallRule(
            RequestMatcher matcher, ServiceCallMode mode, Function<HttpServletRequest, Option<String>> tenant
    ) {
        this(matcher, mode, tenant, false);
    }

    public static ServiceCallRule userDelegation(RequestMatcher matcher) {
        return new ServiceCallRule(matcher, ServiceCallMode.USER, request -> Option.none(), true);
    }

    public boolean allows(ServiceCallMode requested) {
        return mode == requested;
    }

    public boolean grants(ServiceCallMode requested) {
        return allows(requested) && (requested == ServiceCallMode.SERVICE || authorizeUser);
    }
}
