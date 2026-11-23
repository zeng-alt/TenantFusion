package com.github.zeng.alt.feign.client;

import com.github.zeng.alt.feign.api.ServiceCallProperties;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.openfeign.FeignAutoConfiguration;
import org.springframework.cloud.openfeign.FeignClientSpecification;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ImportRuntimeHints;

/**
 * 为所有 Feign 子上下文安装按注解启用的公共服务调用协议。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@AutoConfiguration(before = FeignAutoConfiguration.class)
@EnableConfigurationProperties(ServiceCallProperties.class)
@ImportRuntimeHints(ServiceCallClientRuntimeHints.class)
public class ServiceCallClientAutoConfiguration {
    @Bean
    public FeignClientSpecification serviceCallFeignSpecification() {
        // OpenFeign AOT 用 default 标识默认配置，不将其作为客户端 Bean 解析。
        return new FeignClientSpecification("default.serviceCall", "default", new Class<?>[]{ServiceCallFeignConfiguration.class});
    }
}
