package com.github.zeng.alt.notification.server;

import com.github.zeng.alt.notification.Notification;
import io.reactivex.rxjava3.core.Flowable;
import io.reactivex.rxjava3.processors.FlowableProcessor;
import io.reactivex.rxjava3.processors.PublishProcessor;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 在订阅时固定租户和账号，持久化消息和临时消息共用在线推送通道。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public class InboxChanges {
    private final FlowableProcessor<InboxDeliveryDto> changes =
            PublishProcessor.<InboxDeliveryDto>create().toSerialized();

    /** 临时消息在事务提交后直接推送，不写入事件日志。 */
    public void afterCommit(Notification notice) {
        afterCommit(new InboxDeliveryDto(null, notice));
    }

    @TransactionalEventListener(fallbackExecution = true)
    public void afterCommit(InboxDeliveryDto delivery) {
        changes.onNext(delivery);
    }

    public Flowable<NotificationPushVO> subscribe(InboxRecipient recipient) {
        return changes.filter(delivery -> recipient.tenant().equals(delivery.notice().tenant())
                        && recipient.username().equals(delivery.notice().recipient()))
                .map(delivery -> {
                    final Notification notice = delivery.notice();
                    return new NotificationPushVO(delivery.id(), notice.subject(), notice.content(),
                            notice.category(), notice.referenceId(), notice.targetPath(), notice.persistent());
                });
    }
}
