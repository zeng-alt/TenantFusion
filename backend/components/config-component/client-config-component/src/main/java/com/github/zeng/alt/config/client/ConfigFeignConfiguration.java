package com.github.zeng.alt.config.client;

import feign.codec.Decoder;
import feign.codec.StringDecoder;
import org.springframework.cloud.openfeign.clientconfig.FeignClientConfigurer;
import org.springframework.context.annotation.Bean;

/**
 * businessConfig 子上下文专属配置，协议校验由 ConfigRemoteTemplate 完成。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@org.springframework.context.annotation.Import(com.github.zeng.alt.feign.client.ServiceCallFeignConfiguration.class)
public class ConfigFeignConfiguration {
    @Bean
    public Decoder configDecoder() {
        return new StringDecoder();
    }

    @Bean
    public FeignClientConfigurer configFeignClientConfigurer() {
        return new FeignClientConfigurer() {
            @Override
            public boolean inheritParentConfiguration() {
                return false;
            }
        };
    }
}
