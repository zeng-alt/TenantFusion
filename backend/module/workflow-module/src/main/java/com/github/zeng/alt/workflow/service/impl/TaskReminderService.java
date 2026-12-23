package com.github.zeng.alt.workflow.service.impl;

import com.github.zeng.alt.camunda.engine.api.task.TaskApi;
import com.github.zeng.alt.camunda.engine.api.task.TaskInfo;
import com.github.zeng.alt.camunda.engine.api.task.TaskQuery;
import com.github.zeng.alt.workflow.entity.AssignmentEntity;
import com.github.zeng.alt.workflow.repository.AssignmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Set;

/**
 * 定时检查引擎实际可办任务，包括由定时器和外部服务创建的任务。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Service
@RequiredArgsConstructor
public class TaskReminderService {
    private final TaskApi tasks;
    private final ApprovalJournal journal;
    private final AssignmentRepository rules;

    @Transactional(rollbackFor = Exception.class)
    public boolean inspect(int pageNo) {
        final var query = TaskQuery.builder().tenantId(WorkflowIdentity.tenant()).suspended(false)
                .pageNo(pageNo).pageSize(100).build();
        final var page = tasks.query(query).getData();
        final var now = LocalDateTime.now();
        page.getPageData().stream().filter(task -> WorkflowIdentity.tenant().equals(task.getTenantId()))
                .filter(task -> StringUtils.hasText(task.getAssignee())).forEach(task -> inspect(task, now));
        return !page.getPageData().isEmpty() && (long) pageNo * 100 < page.getTotal();
    }

    void inspect(TaskInfo task, LocalDateTime now) {
        final var previous = journal.assignment(task.getId());
        if (previous.exists(row -> "proxy".equals(row.getAction()) && task.getAssignee().equals(row.getTarget()))) {
            final String owner = previous.get().getActor();
            if (!rules.findByKindAndPrincipal("proxy", owner)
                    .exists(rule -> active(rule, now) && task.getAssignee().equals(rule.getSubstitute()))) {
                change(task, owner, "restore");
                return;
            }
        } else if (!Boolean.TRUE.equals(task.getPending())
                && !previous.exists(row -> Set.of("transfer", "claim", "resolve", "signed").contains(row.getAction()))) {
            final var proxy = rules.findByKindAndPrincipal("proxy", task.getAssignee()).filter(rule -> active(rule, now));
            if (proxy.isDefined()) {
                change(task, proxy.get().getSubstitute(), "proxy");
                return;
            }
        }
        journal.assigned(task, task.getAssignee());
        if (task.getDueDate() != null && !task.getDueDate().isAfter(now)) {
            journal.overdue(task);
        }
    }

    private boolean active(AssignmentEntity rule, LocalDateTime now) {
        return !now.isBefore(rule.getStartsAt()) && now.isBefore(rule.getEndsAt());
    }

    private void change(TaskInfo task, String target, String action) {
        tasks.assign(task.getId(), target);
        journal.reassign(task, target, action);
    }
}
