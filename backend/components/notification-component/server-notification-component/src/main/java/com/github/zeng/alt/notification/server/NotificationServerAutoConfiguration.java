package com.github.zeng.alt.notification.server;

import com.github.zeng.alt.feign.api.ServiceCallMode;
import com.github.zeng.alt.feign.security.ServiceCallRule;
import com.github.zeng.alt.feign.security.ServiceCallRulesCustomizer;
import com.github.zeng.alt.notification.Notification;
import com.github.zeng.alt.notification.NotificationApi;
import com.github.zeng.alt.notification.NotificationChannel;
import com.github.zeng.alt.notification.NotificationTemplate;
import io.vavr.control.Option;
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ImportRuntimeHints;
import org.springframework.http.HttpMethod;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

/**
 * 装配本地通知模板、收件箱及服务调用授权规则。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@AutoConfiguration
@RegisterReflectionForBinding({Notification.class, InboxDeliveryDto.class, InboxVO.class, NotificationPushVO.class})
@ImportRuntimeHints(NotificationRuntimeHints.class)
public class NotificationServerAutoConfiguration {
    @Bean
    @ConditionalOnMissingBean(NotificationTemplate.class)
    NotificationService notificationService(
            NotificationStore store,
            ObjectProvider<NotificationChannel> channels,
            ApplicationEventPublisher events,
            InboxChanges changes
    ) {
        return new NotificationService(store, channels, events, changes);
    }

    @Bean
    @ConditionalOnMissingBean
    InboxService inboxService(NotificationStore store) {
        return new InboxService(store);
    }

    @Bean
    @ConditionalOnMissingBean
    InboxChanges inboxChanges() {
        return new InboxChanges();
    }

    @Bean
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    NotificationController notificationController(NotificationTemplate notifications, InboxService inbox) {
        return new NotificationController(notifications, inbox);
    }

    @Bean
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    ServiceCallRulesCustomizer notificationServiceRules() {
        final var send = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, NotificationApi.SEND_PATH);
        return rules -> rules.add(new ServiceCallRule(send, ServiceCallMode.SERVICE,
                request -> Option.of(request.getParameter(NotificationApi.TENANT))));
    }
}
