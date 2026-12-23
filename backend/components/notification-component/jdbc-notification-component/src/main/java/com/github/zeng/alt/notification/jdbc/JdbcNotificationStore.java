package com.github.zeng.alt.notification.jdbc;

import com.github.zeng.alt.api.exception.BaseException;
import com.github.zeng.alt.notification.Notification;
import com.github.zeng.alt.notification.server.InboxRecipient;
import com.github.zeng.alt.notification.server.InboxVO;
import com.github.zeng.alt.notification.server.NotificationStore;
import io.vavr.control.Option;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;

import java.time.LocalDateTime;

/**
 * JDBC 站内信存储，显式限定行租户。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RequiredArgsConstructor
class JdbcNotificationStore implements NotificationStore {
    private static final String COUNT =
            "SELECT COUNT(*) FROM notification_message WHERE tenant_by = ? AND recipient = ?";
    private final JdbcClient client;

    @Override
    public boolean exists(Notification notice) {
        return client.sql(COUNT + " AND dedup_key = ? AND category = ?")
                .params(notice.tenant(), notice.recipient(), notice.dedupKey(), notice.category())
                .query(Long.class).single() > 0;
    }

    @Override
    public long save(Notification notice) {
        final var keys = new GeneratedKeyHolder();
        client.sql("""
                INSERT INTO notification_message
                    (id, tenant_by, recipient, subject, content, reference_id, target_path,
                     dedup_key, category, sent_at, created_date)
                VALUES (nextval('notification_message_id_seq'), ?, ?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP)
                """)
                .params(notice.tenant(), notice.recipient(), notice.subject(), notice.content(),
                        notice.referenceId(), notice.targetPath(), notice.dedupKey(), notice.category(),
                        LocalDateTime.now())
                .update(keys, "id");
        return Option.of(keys.getKey()).map(Number::longValue)
                .getOrElseThrow(() -> new BaseException("保存消息时未返回收件箱主键"));
    }

    @Override
    public Page<InboxVO> page(InboxRecipient recipient, Pageable page) {
        final var rows = client.sql("""
                SELECT id, subject, content, category, reference_id, target_path, sent_at, read_at
                FROM notification_message
                WHERE tenant_by = ? AND recipient = ?
                ORDER BY sent_at DESC, id DESC LIMIT ? OFFSET ?
                """)
                .params(recipient.tenant(), recipient.username(), page.getPageSize(), page.getOffset())
                .query(InboxVO.class).list();
        final long count = client.sql(COUNT).params(recipient.tenant(), recipient.username())
                .query(Long.class).single();
        return new PageImpl<>(rows, page, count);
    }

    @Override
    public long unread(InboxRecipient recipient) {
        return client.sql(COUNT + " AND read_at IS NULL")
                .params(recipient.tenant(), recipient.username()).query(Long.class).single();
    }

    @Override
    public void read(InboxRecipient recipient, long id) {
        client.sql("""
                UPDATE notification_message SET read_at = CURRENT_TIMESTAMP, last_modified_date = CURRENT_TIMESTAMP
                WHERE tenant_by = ? AND recipient = ? AND id = ? AND read_at IS NULL
                """).params(recipient.tenant(), recipient.username(), id).update();
    }
}
