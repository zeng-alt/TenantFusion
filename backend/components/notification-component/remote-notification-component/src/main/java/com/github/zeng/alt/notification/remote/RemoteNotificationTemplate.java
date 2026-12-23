package com.github.zeng.alt.notification.remote;

import com.github.zeng.alt.api.exception.BaseException;
import com.github.zeng.alt.notification.Notification;
import com.github.zeng.alt.notification.NotificationDeliveryHelper;
import com.github.zeng.alt.notification.NotificationTemplate;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 业务事务提交后再发往消息服务。无事务的调用立即投递。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RequiredArgsConstructor
public class RemoteNotificationTemplate implements NotificationTemplate {
    private final ApplicationEventPublisher events;
    private final NotificationFeignClient client;

    @Override
    public void send(Notification notice) {
        if (notice.persistent()) {
            events.publishEvent(notice);
            return;
        }
        NotificationDeliveryHelper.afterCommit(() -> deliver(notice));
    }

    @TransactionalEventListener(fallbackExecution = true)
    public void deliver(Notification notice) {
        if (!client.send(notice.tenant(), notice).isSuccess()) {
            throw new BaseException("消息服务拒绝投递");
        }
    }
}
