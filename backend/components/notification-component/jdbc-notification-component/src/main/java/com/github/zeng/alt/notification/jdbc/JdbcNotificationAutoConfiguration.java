package com.github.zeng.alt.notification.jdbc;

import com.github.zeng.alt.notification.server.NotificationStore;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * 通过宿主的租户数据源访问消息表。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@AutoConfiguration
public class JdbcNotificationAutoConfiguration {
    @Bean
    @ConditionalOnMissingBean(NotificationStore.class)
    public NotificationStore jdbcNotificationStore(JdbcClient client) {
        return new JdbcNotificationStore(client);
    }
}
