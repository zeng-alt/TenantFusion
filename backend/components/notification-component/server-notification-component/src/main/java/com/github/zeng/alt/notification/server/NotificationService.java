package com.github.zeng.alt.notification.server;

import com.github.zeng.alt.api.exception.BaseException;
import com.github.zeng.alt.notification.Notification;
import com.github.zeng.alt.notification.NotificationChannel;
import com.github.zeng.alt.notification.NotificationDeliveryHelper;
import com.github.zeng.alt.notification.NotificationTemplate;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 按发送方的持久化选项分发站内信和临时通知。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RequiredArgsConstructor
public class NotificationService implements NotificationTemplate {
    private final NotificationStore store;
    private final ObjectProvider<NotificationChannel> channels;
    private final ApplicationEventPublisher events;
    private final InboxChanges changes;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void send(Notification notice) {
        if (!notice.tenant().equals(TenantContextHolder.getTenantId())) {
            throw new BaseException("通知租户不匹配");
        }
        if (!notice.persistent()) {
            NotificationDeliveryHelper.afterCommit(() -> {
                deliver(notice);
                changes.afterCommit(notice);
            });
            return;
        }
        if (StringUtils.hasText(notice.dedupKey()) && store.exists(notice)) {
            return;
        }
        final long id = store.save(notice);
        deliver(notice);
        events.publishEvent(new InboxDeliveryDto(Long.toString(id), notice));
    }

    private void deliver(Notification notice) {
        channels.orderedStream().forEach(channel -> channel.deliver(notice));
    }
}
