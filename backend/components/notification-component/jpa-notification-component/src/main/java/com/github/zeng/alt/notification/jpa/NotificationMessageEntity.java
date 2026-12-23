package com.github.zeng.alt.notification.jpa;

import com.github.zeng.alt.domain.key.SnowflakeId;
import com.github.zeng.alt.tenant.row.TenantBaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 保存跨业务的用户消息。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Entity
@Table(name = "notification_message", indexes = {
        @Index(name = "ix_notification_message_0", columnList = "tenant_by,recipient,sent_at"),
        @Index(name = "ix_notification_message_1", columnList = "tenant_by,dedup_key,category,recipient")
})
@Getter
@Setter
public class NotificationMessageEntity extends TenantBaseEntity<Long> {
    @Id
    @SnowflakeId
    private Long id;

    @Column(name = "recipient")
    private String recipient;

    @Column(name = "subject")
    private String subject;

    @Column(name = "content", length = 4000)
    private String content;

    @Column(name = "target_path", length = 1024)
    private String targetPath;

    @Column(name = "reference_id")
    private String referenceId;

    @Column(name = "dedup_key")
    private String dedupKey;

    @Column(name = "category", length = 32)
    private String category;

    @Column(name = "sent_at")
    private LocalDateTime sentAt;

    @Column(name = "read_at")
    private LocalDateTime readAt;
}
