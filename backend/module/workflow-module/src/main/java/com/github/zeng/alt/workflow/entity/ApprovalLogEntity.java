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
 * 流程动作和当时的办理人、任务快照。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Entity
@Table(name = "wf_approval_log", indexes = {
        @Index(name = "ix_wf_approval_log_0", columnList = "tenant_by,process_instance_id,occurred_at"),
        @Index(name = "ix_wf_approval_log_1", columnList = "tenant_by,actor,action,occurred_at"),
        @Index(name = "ix_wf_approval_log_2", columnList = "tenant_by,target,action,occurred_at"),
        @Index(name = "ix_wf_approval_log_3", columnList = "tenant_by,task_id,action")
})
@Getter
@Setter
public class ApprovalLogEntity extends TenantBaseEntity<Long> {
    @Id
    @SnowflakeId
    private Long id;

    @Column(name = "process_instance_id")
    private String processInstanceId;

    @Column(name = "process_definition_name")
    private String processDefinitionName;

    @Column(name = "process_definition_key")
    private String processDefinitionKey;

    @Column(name = "business_key")
    private String businessKey;

    @Column(name = "initiator")
    private String initiator;

    @Column(name = "task_id")
    private String taskId;

    @Column(name = "task_name")
    private String taskName;

    @Column(name = "actor")
    private String actor;

    @Column(name = "action", length = 32)
    private String action;

    @Column(name = "target")
    private String target;

    @Column(name = "comment", length = 2000)
    private String comment;

    @Column(name = "occurred_at")
    private LocalDateTime occurredAt;
}
