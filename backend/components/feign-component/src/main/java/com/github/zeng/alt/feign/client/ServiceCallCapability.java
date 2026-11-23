package com.github.zeng.alt.feign.client;

import com.github.zeng.alt.feign.api.ServiceCallHeaders;
import feign.Capability;
import feign.RequestInterceptor;

/**
 * 在每个拦截器执行后移除内部调用的用户 JWT，避免父级拦截器顺序重新引入它。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public final class ServiceCallCapability implements Capability {
    @Override
    public RequestInterceptor enrich(RequestInterceptor interceptor) {
        return request -> {
            interceptor.apply(request);
            if (request.headers().containsKey(ServiceCallHeaders.MODE)) {
                request.removeHeader("Authorization");
            }
        };
    }
}
