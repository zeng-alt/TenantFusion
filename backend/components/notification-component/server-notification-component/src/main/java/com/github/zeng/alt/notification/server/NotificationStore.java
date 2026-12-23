package com.github.zeng.alt.notification.server;

import com.github.zeng.alt.notification.Notification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * 站内信存储契约。每次读写均限定租户和收件人。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public interface NotificationStore {
    boolean exists(Notification notice);

    /** 保存消息并返回收件箱主键。 */
    long save(Notification notice);

    Page<InboxVO> page(InboxRecipient recipient, Pageable page);

    long unread(InboxRecipient recipient);

    void read(InboxRecipient recipient, long id);
}
