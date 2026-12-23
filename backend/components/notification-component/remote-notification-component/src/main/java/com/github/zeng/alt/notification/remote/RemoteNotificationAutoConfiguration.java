package com.github.zeng.alt.notification.remote;

import com.github.zeng.alt.notification.Notification;
import com.github.zeng.alt.notification.NotificationTemplate;
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;

/**
 * 为业务服务装配远程通知入口。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@AutoConfiguration(afterName = "com.github.zeng.alt.notification.server.NotificationServerAutoConfiguration")
@EnableFeignClients(clients = NotificationFeignClient.class)
@RegisterReflectionForBinding(Notification.class)
public class RemoteNotificationAutoConfiguration {
    @Bean
    @ConditionalOnMissingBean(NotificationTemplate.class)
    RemoteNotificationTemplate remoteNotificationTemplate(
            ApplicationEventPublisher events, NotificationFeignClient client
    ) {
        return new RemoteNotificationTemplate(events, client);
    }
}
