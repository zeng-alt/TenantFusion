package com.github.zeng.alt.notification.remote;

import com.github.zeng.alt.feign.client.ServiceCallFeignConfiguration;
import org.springframework.cloud.openfeign.clientconfig.FeignClientConfigurer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

/**
 * 仅启用服务调用协议，不透传用户请求拦截器。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Import(ServiceCallFeignConfiguration.class)
public class NotificationFeignConfiguration {
    @Bean
    FeignClientConfigurer notificationFeignConfigurer() {
        return new FeignClientConfigurer() {
            @Override
            public boolean inheritParentConfiguration() {
                return false;
            }
        };
    }
}
