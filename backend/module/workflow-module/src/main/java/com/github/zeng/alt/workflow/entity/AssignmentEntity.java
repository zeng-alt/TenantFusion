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
 * 租户内的直属领导、部门负责人和限时审批代理。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Entity
@Table(name = "wf_assignment", indexes = {
        @Index(name = "ix_wf_assignment_0", unique = true, columnList = "tenant_by,kind,principal")
})
@Getter
@Setter
public class AssignmentEntity extends TenantBaseEntity<Long> {
    @Id
    @SnowflakeId
    private Long id;

    @Column(name = "kind", length = 24)
    private String kind;

    @Column(name = "principal")
    private String principal;

    @Column(name = "substitute")
    private String substitute;

    @Column(name = "starts_at")
    private LocalDateTime startsAt;

    @Column(name = "ends_at")
    private LocalDateTime endsAt;
}
