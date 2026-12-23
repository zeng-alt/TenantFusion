package com.github.zeng.alt.workflow.model;

import java.time.LocalDateTime;

/**
 * 工作台审批记录。
 *
 * @param id 流水标识
 * @param processInstanceId 实例标识
 * @param processDefinitionName 流程名
 * @param processDefinitionKey 流程编码
 * @param businessKey 业务编号
 * @param initiator 发起人
 * @param taskId 任务标识
 * @param taskName 节点名称
 * @param actor 办理账号
 * @param action 操作
 * @param target 接收账号
 * @param comment 意见
 * @param occurredAt 操作时间
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record ApprovalLogVO(
    String id,
    String processInstanceId,
    String processDefinitionName,
    String processDefinitionKey,
    String businessKey,
    String initiator,
    String taskId,
    String taskName,
    String actor,
    String action,
    String target,
    String comment,
    LocalDateTime occurredAt
) {
}
