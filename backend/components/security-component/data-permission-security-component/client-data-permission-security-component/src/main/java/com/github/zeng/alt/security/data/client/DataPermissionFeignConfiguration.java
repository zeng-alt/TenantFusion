package com.github.zeng.alt.security.data.client;

import com.github.zeng.alt.feign.client.ServiceCallFeignConfiguration;
import org.springframework.cloud.openfeign.clientconfig.FeignClientConfigurer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

/**
 * 仅使用数据权限内部协议的身份拦截器。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Import(ServiceCallFeignConfiguration.class)
public class DataPermissionFeignConfiguration {
    @Bean
    FeignClientConfigurer dataPermissionFeignConfigurer() {
        return new FeignClientConfigurer() {
            @Override
            public boolean inheritParentConfiguration() {
                return false;
            }
        };
    }
}
