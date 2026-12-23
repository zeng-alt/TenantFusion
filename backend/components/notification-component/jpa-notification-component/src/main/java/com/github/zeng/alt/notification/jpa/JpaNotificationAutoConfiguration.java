package com.github.zeng.alt.notification.jpa;

import com.github.zeng.alt.notification.server.NotificationStore;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurationPackage;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

/**
 * 自动发现消息实体与仓储，同时引入两种存储时优先使用 JPA。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@AutoConfiguration(beforeName = "com.github.zeng.alt.notification.jdbc.JdbcNotificationAutoConfiguration")
@AutoConfigurationPackage(basePackageClasses = NotificationMessageEntity.class)
public class JpaNotificationAutoConfiguration {
    @Bean
    @ConditionalOnMissingBean
    NotificationMessageMapper notificationMessageMapper() {
        return new NotificationMessageMapperImpl();
    }

    @Bean
    @ConditionalOnMissingBean(NotificationStore.class)
    NotificationStore jpaNotificationStore(NotificationMessageRepository repository, NotificationMessageMapper mapper) {
        return new JpaNotificationStore(repository, mapper);
    }
}
