package com.github.zeng.alt.workflow.entity;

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
 * 仅发起人可读的申请草稿。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Entity
@Table(name = "wf_start_draft", indexes = {
        @Index(name = "ix_wf_start_draft_0", columnList = "tenant_by,creator,saved_at")
})
@Getter
@Setter
public class StartDraftEntity extends TenantBaseEntity<Long> {
    @Id
    @SnowflakeId
    private Long id;

    @Column(name = "creator")
    private String creator;

    @Column(name = "title")
    private String title;

    @Column(name = "payload", length = 1000000)
    private String payload;

    @Column(name = "saved_at")
    private LocalDateTime savedAt;
}
