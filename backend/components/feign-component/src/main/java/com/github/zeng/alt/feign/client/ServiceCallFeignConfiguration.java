package com.github.zeng.alt.feign.client;

import com.github.zeng.alt.feign.api.ServiceCallProperties;
import com.github.zeng.alt.feign.api.UserTicketTemplate;
import io.vavr.control.Either;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;

/**
 * 应用于 Feign 子上下文的公共协议配置，未标注的客户端不受影响。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@EnableConfigurationProperties(ServiceCallProperties.class)
@ConditionalOnProperty(prefix = "feign.service", name = "enabled", havingValue = "true", matchIfMissing = true)
public class ServiceCallFeignConfiguration {
    @Bean
    @ConditionalOnMissingBean(ServiceCallCapability.class)
    public ServiceCallCapability serviceCallCapability() {
        return new ServiceCallCapability();
    }

    @Bean
    @ConditionalOnMissingBean(ServiceCallRequestInterceptor.class)
    public ServiceCallRequestInterceptor serviceCallRequestInterceptor(
            ServiceCallProperties properties, Environment environment,
            ObjectProvider<UserTicketTemplate> tickets
    ) {
        return new ServiceCallRequestInterceptor(properties, environment, () -> tickets.getIfAvailable(
                () -> () -> Either.left("USER calls require an enabled user ticket service")).getUserTicket());
    }
}
