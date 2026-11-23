package com.github.zeng.alt.security.abac.client.remote;

import com.github.zeng.alt.feign.client.ServiceCallFeignConfiguration;
import com.github.zeng.alt.security.abac.client.config.AbacClientProperties;
import feign.Request;
import java.util.concurrent.TimeUnit;
import org.springframework.cloud.openfeign.clientconfig.FeignClientConfigurer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

/**
 * 仅作用于 abacPolicies 命名子上下文，不继承其他 Feign 客户端的用户凭据拦截器。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Import(ServiceCallFeignConfiguration.class)
public class AbacFeignConfiguration {
    @Bean
    public Request.Options abacRequestOptions(AbacClientProperties properties) {
        return new Request.Options(properties.getConnectTimeout().toMillis(), TimeUnit.MILLISECONDS,
                properties.getReadTimeout().toMillis(), TimeUnit.MILLISECONDS, false);
    }

    @Bean
    public FeignClientConfigurer abacFeignClientConfigurer() {
        return new FeignClientConfigurer() {
            @Override
            public boolean inheritParentConfiguration() {
                return false;
            }
        };
    }
}
