package com.github.zeng.alt.notification.sse;

import com.github.zeng.alt.notification.server.InboxChanges;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.context.annotation.Bean;

import java.time.Duration;

/**
 * 按需启用 SSE 通知。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnProperty(prefix = "alt.notification.sse", name = "enabled", havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(SseNotificationAutoConfiguration.SseNotificationProperties.class)
public class SseNotificationAutoConfiguration {
    @Bean
    @ConditionalOnMissingBean
    SseNotificationController sseNotificationController(
            InboxChanges changes, SseNotificationProperties properties
    ) {
        return new SseNotificationController(changes, properties.timeout());
    }

    /**
     * @param timeout 单次连接的最长保持时间
     */
    @ConfigurationProperties("alt.notification.sse")
    public record SseNotificationProperties(@DefaultValue("120s") Duration timeout) {
    }
}
