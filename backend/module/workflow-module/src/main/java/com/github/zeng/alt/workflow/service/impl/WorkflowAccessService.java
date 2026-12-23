package com.github.zeng.alt.workflow.service.impl;

import com.github.zeng.alt.api.exception.BaseException;
import com.github.zeng.alt.camunda.engine.api.history.HistoricProcessInstanceInfo;
import com.github.zeng.alt.camunda.engine.api.history.HistoryApi;
import com.github.zeng.alt.camunda.engine.api.history.TaskHistoryQuery;
import com.github.zeng.alt.camunda.engine.api.task.TaskApi;
import com.github.zeng.alt.camunda.engine.api.task.TaskInfo;
import com.github.zeng.alt.camunda.engine.api.task.TaskQuery;
import com.github.zeng.alt.security.api.AuthHelper;
import com.github.zeng.alt.workflow.repository.ApprovalLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 只信任当前租户的引擎记录和参与关系。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Service
@RequiredArgsConstructor
public class WorkflowAccessService {
    private final TaskApi tasks;
    private final HistoryApi history;
    private final ApprovalLogRepository logs;
    private final AuthHelper auth;

    public String currentUser() {
        return WorkflowIdentity.user();
    }

    public TaskInfo active(String id) {
        final String actor = WorkflowIdentity.user();
        final var query = TaskQuery.builder().tenantId(WorkflowIdentity.tenant()).id(id).suspended(false)
                .groups(WorkflowIdentity.groups()).userId(actor).pageSize(1).build();
        return tasks.query(query).getData().getPageData().stream()
                .filter(task -> id.equals(task.getId()) && WorkflowIdentity.tenant().equals(task.getTenantId()))
                .filter(task -> task.getAssignee() == null || actor.equals(task.getAssignee())).findFirst()
                .orElseThrow(() -> new BaseException("任务已变更或当前用户无权办理"));
    }

    public HistoricProcessInstanceInfo instance(String id) {
        return history.listProcessInstances(List.of(id), WorkflowIdentity.tenant()).stream()
                .filter(instance -> id.equals(instance.getId()) && WorkflowIdentity.tenant().equals(instance.getTenantId()))
                .findFirst().orElseThrow(() -> new BaseException("流程实例不存在或不可见"));
    }

    public HistoricProcessInstanceInfo participant(String id) {
        final String actor = WorkflowIdentity.user();
        final var instance = instance(id);
        if (auth.hasAdmin() || actor.equals(instance.getStartUserId()) || actor.equals(instance.getInitiator())
                || logs.existsByProcessInstanceIdAndActor(id, actor)
                || logs.existsByProcessInstanceIdAndTarget(id, actor)
                || history.queryTasks(new TaskHistoryQuery(WorkflowIdentity.tenant(), actor, id, null), 1, 1).getData().getTotal() > 0) {
            return instance;
        }
        final var query = TaskQuery.builder().tenantId(WorkflowIdentity.tenant()).processInstanceId(id)
                .userId(actor).groups(WorkflowIdentity.groups()).pageSize(1).build();
        if (tasks.query(query).getData().getTotal() == 0) {
            throw new BaseException("当前用户无权访问该流程");
        }
        return instance;
    }
}
