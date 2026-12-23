package com.github.zeng.alt.notification.longpolling;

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
 * 按需启用长轮询通知。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnProperty(prefix = "alt.notification.long-polling", name = "enabled",
        havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(LongPollingNotificationAutoConfiguration.LongPollingNotificationProperties.class)
public class LongPollingNotificationAutoConfiguration {
    @Bean
    @ConditionalOnMissingBean
    LongPollingNotificationController longPollingNotificationController(
            InboxChanges changes, LongPollingNotificationProperties properties
    ) {
        return new LongPollingNotificationController(changes, properties.timeout());
    }

    /**
     * @param timeout 单次连接的最长保持时间
     */
    @ConfigurationProperties("alt.notification.long-polling")
    public record LongPollingNotificationProperties(@DefaultValue("25s") Duration timeout) {
    }
}
