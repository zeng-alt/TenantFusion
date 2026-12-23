package com.github.zeng.alt.workflow.service.impl;

import com.github.zeng.alt.camunda.engine.api.history.HistoricProcessInstanceInfo;
import com.github.zeng.alt.camunda.engine.api.history.HistoricTaskInfo;
import com.github.zeng.alt.camunda.engine.api.task.TaskInfo;
import com.github.zeng.alt.notification.Notification;
import com.github.zeng.alt.notification.NotificationTemplate;
import com.github.zeng.alt.workflow.entity.ApprovalLogEntity;
import com.github.zeng.alt.workflow.repository.ApprovalLogRepository;
import io.vavr.control.Option;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 审批事件、历史查询和收件人通知共用同一份快照。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Service
@RequiredArgsConstructor
public class ApprovalJournal {
    static final Set<String> HANDLED = Set.of("approve", "reject", "return", "transfer",
            "delegate", "addSign", "removeSign", "resolve", "signed");
    private static final List<String> ASSIGNMENTS = List.of("claim", "unclaim", "transfer", "proxy", "delegate",
            "resolve", "addSign", "removeSign", "signed", "restore");
    private final ApprovalLogRepository logs;
    private final NotificationTemplate notifications;

    public Option<ApprovalLogEntity> assignment(String id) {
        return logs.findFirstByTaskIdAndActionInOrderByOccurredAtDescIdDesc(id, ASSIGNMENTS);
    }

    public void record(HistoricProcessInstanceInfo instance, TaskInfo task, String action, String target, String comment) {
        final var row = snapshot(instance);
        row.setTaskId(task.getId());
        row.setTaskName(task.getName());
        row.setActor(WorkflowIdentity.user());
        row.setAction(action);
        row.setTarget(target);
        row.setComment(comment);
        row.setOccurredAt(LocalDateTime.now());
        logs.save(row);
        final String title = Objects.toString(task.getName(), "流程") + " · " + row.getActor();
        switch (action) {
            case "copy" -> send(task, target, action, "抄送给你 · " + title);
            case "transfer", "delegate", "addSign" -> assigned(task, target);
            case "resolve", "signed", "removeSign" -> send(task, target, action, "任务已归还 · " + title);
            case "approve", "return", "reject" -> send(task, row.getInitiator(), action, switch (action) {
                case "approve" -> "已同意 · " + title;
                case "return" -> "已退回 · " + title;
                default -> "已驳回 · " + title;
            });
            default -> { }
        }
    }

    public void reassign(TaskInfo task, String target, String action) {
        final var row = new ApprovalLogEntity();
        row.setProcessInstanceId(task.getProcessInstanceId());
        row.setTaskId(task.getId());
        row.setTaskName(task.getName());
        row.setActor(task.getAssignee());
        row.setAction(action);
        row.setTarget(target);
        row.setOccurredAt(LocalDateTime.now());
        logs.save(row);
        assigned(task, target);
    }

    public void assigned(TaskInfo task, String recipient) {
        send(task, recipient, "assigned", "待办理 · " + Objects.toString(task.getName(), "流程任务"));
    }

    public void overdue(TaskInfo task) {
        send(task, task.getAssignee(), "overdue", "任务已超时 · " + task.getName());
    }

    public void send(TaskInfo task, String user, String category, String title) {
        if (StringUtils.hasText(user)) {
            final var notice = Notification.builder()
                    .tenant(WorkflowIdentity.tenant())
                    .recipient(user)
                    .category(category)
                    .subject(title.substring(0, Math.min(title.length(), 255)))
                    .referenceId(task.getProcessInstanceId())
                    .persistent(true);
            if (StringUtils.hasText(task.getProcessInstanceId())) {
                notice.targetPath("/my-flow/detail/" + task.getProcessInstanceId());
            }
            if ("assigned".equals(category) || "overdue".equals(category)) {
                notice.dedupKey(task.getId());
            }
            notifications.send(notice.build());
        }
    }

    static ApprovalLogEntity historical(HistoricTaskInfo task, HistoricProcessInstanceInfo instance) {
        final var row = snapshot(instance);
        row.setTaskId(task.getId());
        row.setTaskName(task.getName());
        row.setActor(task.getAssignee());
        row.setOccurredAt(task.getEndTime());
        row.setAction("completed");
        return row;
    }

    private static ApprovalLogEntity snapshot(HistoricProcessInstanceInfo instance) {
        final var row = new ApprovalLogEntity();
        row.setProcessInstanceId(instance.getId());
        row.setProcessDefinitionName(instance.getProcessDefinitionName());
        row.setProcessDefinitionKey(instance.getProcessDefinitionKey());
        row.setBusinessKey(instance.getBusinessKey());
        row.setInitiator(Option.of(instance.getInitiator()).getOrElse(instance.getStartUserId()));
        return row;
    }
}
