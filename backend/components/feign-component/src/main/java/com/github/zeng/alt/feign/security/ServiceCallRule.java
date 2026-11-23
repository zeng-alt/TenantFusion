package com.github.zeng.alt.feign.security;

import com.github.zeng.alt.feign.api.ServiceCallMode;
import com.github.zeng.alt.feign.api.ServiceCredentialDto;
import io.vavr.control.Option;
import jakarta.servlet.http.HttpServletRequest;
import java.util.function.BiPredicate;
import java.util.function.Function;
import org.springframework.security.web.util.matcher.RequestMatcher;

/**
 * 内部接口的模式、服务权限及业务资源边界。
 *
 * @param matcher HTTP 方法及路径匹配器
 * @param mode 允许的调用模式
 * @param scope 必须具备的服务权限
 * @param resources 业务资源范围检查
 * @param tenant SERVICE 调用需要建立的数据租户
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record ServiceCallRule(
    RequestMatcher matcher,
    ServiceCallMode mode,
    String scope,
    BiPredicate<ServiceCredentialDto, HttpServletRequest> resources,
    Function<HttpServletRequest, Option<String>> tenant
) {
    public ServiceCallRule(RequestMatcher matcher, ServiceCallMode mode, String scope) {
        this(matcher, mode, scope, (client, request) -> true, request -> Option.none());
    }

    public boolean allows(ServiceCredentialDto client, HttpServletRequest request, ServiceCallMode requested) {
        return mode == requested && client.scopes().contains(scope) && resources.test(client, request);
    }
}
