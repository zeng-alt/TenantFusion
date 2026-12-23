package com.github.zeng.alt.notification.jpa;

import com.github.zeng.alt.notification.Notification;
import com.github.zeng.alt.notification.server.InboxRecipient;
import com.github.zeng.alt.notification.server.InboxVO;
import com.github.zeng.alt.notification.server.NotificationStore;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;

/**
 * 使用行级租户实体保存站内信，独立库模式下也按租户限定收件人。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RequiredArgsConstructor
class JpaNotificationStore implements NotificationStore {
    private final NotificationMessageRepository repository;
    private final NotificationMessageMapper mapper;

    @Override
    public boolean exists(Notification notice) {
        return repository.existsByTenantByAndDedupKeyAndCategoryAndRecipient(
                notice.tenant(), notice.dedupKey(), notice.category(), notice.recipient());
    }

    @Override
    public long save(Notification notice) {
        return repository.save(mapper.toEntity(notice)).getId();
    }

    @Override
    public Page<InboxVO> page(InboxRecipient recipient, Pageable page) {
        return repository.findByTenantByAndRecipientOrderBySentAtDescIdDesc(
                recipient.tenant(), recipient.username(), page).map(mapper::toVO);
    }

    @Override
    public long unread(InboxRecipient recipient) {
        return repository.countByTenantByAndRecipientAndReadAtIsNull(recipient.tenant(), recipient.username());
    }

    @Override
    public void read(InboxRecipient recipient, long id) {
        repository.findByIdAndTenantByAndRecipient(id, recipient.tenant(), recipient.username())
                .filter(row -> row.getReadAt() == null).forEach(row -> row.setReadAt(LocalDateTime.now()));
    }
}
