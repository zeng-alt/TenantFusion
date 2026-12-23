package com.github.zeng.alt.notification.jpa;

import io.vavr.control.Option;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 当前租户的消息收件箱。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public interface NotificationMessageRepository extends JpaRepository<NotificationMessageEntity, Long> {
    Page<NotificationMessageEntity> findByTenantByAndRecipientOrderBySentAtDescIdDesc(
            String tenant, String recipient, Pageable page
    );
    Option<NotificationMessageEntity> findByIdAndTenantByAndRecipient(Long id, String tenant, String recipient);
    long countByTenantByAndRecipientAndReadAtIsNull(String tenant, String recipient);
    boolean existsByTenantByAndDedupKeyAndCategoryAndRecipient(
            String tenant, String dedupKey, String category, String recipient
    );
}
