package com.github.zeng.alt.workflow.service.impl;

import com.github.zeng.alt.api.exception.BaseException;
import com.github.zeng.alt.camunda.engine.api.history.HistoricProcessInstanceInfo;
import com.github.zeng.alt.camunda.engine.api.history.HistoryApi;
import com.github.zeng.alt.camunda.engine.api.process.ProcessInstanceApi;
import com.github.zeng.alt.camunda.engine.api.task.TaskApi;
import com.github.zeng.alt.camunda.engine.api.task.TaskInfo;
import com.github.zeng.alt.workflow.model.ApprovalCmd;
import com.github.zeng.alt.workflow.model.CompleteTaskCmd;
import com.github.zeng.alt.workflow.service.TaskService;
import io.vavr.control.Option;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 所有任务操作共用登录主体、活动任务校验和事件记录。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Service
@RequiredArgsConstructor
public class ApprovalService {
    private final TaskApi tasks;
    private final ProcessInstanceApi instances;
    private final HistoryApi history;
    private final TaskService forms;
    private final WorkflowAccessService access;
    private final WorkflowDirectory directory;
    private final ApprovalJournal journal;

    /**
     * @param actions 当前可执行动作
     * @param nodes 可退回的已完成节点
     */
    public record Options(List<String> actions, Map<String, String> nodes) { }

    public Options options(String id) {
        return options(access.active(id));
    }

    private Options options(TaskInfo task) {
        if (task.getAssignee() == null) {
            return new Options(List.of("claim"), Map.of());
        }
        final String last = journal.assignment(task.getId()).map(row -> row.getAction()).getOrElse("");
        if (Boolean.TRUE.equals(task.getPending())) {
            return new Options(List.of("addSign".equals(last) ? "signed" : "resolve", "copy"), Map.of());
        }
        final var nodes = previousNodes(task);
        final var actions = new java.util.ArrayList<>(List.of(
                "approve", "reject", "transfer", "delegate", "copy", "addSign"));
        if (!nodes.isEmpty()) {
            actions.add("return");
        }
        if ("claim".equals(last)) {
            actions.add("unclaim");
        }
        return new Options(List.copyOf(actions), nodes);
    }

    private Map<String, String> previousNodes(TaskInfo task) {
        final String pid = task.getProcessInstanceId();
        if (tasks.getActiveTasks(pid).size() != 1) {
            return Map.of();
        }
        final var nodes = new LinkedHashMap<String, String>();
        history.activities(pid).stream().filter(activity -> "userTask".equals(activity.getActivityType()))
                .filter(activity -> activity.getEndTime() != null && !Boolean.TRUE.equals(activity.getCanceled()))
                .filter(activity -> !task.getTaskDefinitionKey().equals(activity.getActivityId()))
                .forEach(activity -> nodes.put(activity.getActivityId(),
                        Objects.toString(activity.getActivityName(), activity.getActivityId())));
        return Map.copyOf(nodes);
    }

    @Transactional(rollbackFor = Exception.class)
    public void execute(String id, ApprovalCmd cmd) {
        if ("removeSign".equals(cmd.action())) {
            removeSign(id, cmd);
            return;
        }
        final var task = access.active(id);
        final var options = options(task);
        if (!options.actions().contains(cmd.action())) {
            throw new BaseException("当前任务不支持此操作，请刷新后重试");
        }
        if (Set.of("return", "reject").contains(cmd.action()) && !StringUtils.hasText(cmd.comment())) {
            throw new BaseException("请填写退回或驳回原因");
        }
        if ("return".equals(cmd.action()) && (!StringUtils.hasText(cmd.node()) || !options.nodes().containsKey(cmd.node()))) {
            throw new BaseException("仅可退回到本实例曾完成的其他用户任务");
        }
        final var instance = access.instance(task.getProcessInstanceId());
        final String target = target(task, cmd);
        apply(task, cmd, target);
        journal.record(instance, task, cmd.action(), target, cmd.comment());
        if (Set.of("approve", "return").contains(cmd.action())) {
            tasks.getActiveTasks(instance.getId()).forEach(next -> journal.assigned(next, next.getAssignee()));
        }
    }

    private String target(TaskInfo task, ApprovalCmd cmd) {
        return switch (cmd.action()) {
            case "transfer", "delegate", "copy", "addSign" -> {
                if (WorkflowIdentity.user().equals(cmd.target())) {
                    throw new BaseException("请选择其他用户");
                }
                yield directory.require("users", cmd.target());
            }
            case "resolve", "signed" -> journal.assignment(task.getId())
                    .filter(row -> Set.of("delegate", "addSign").contains(row.getAction()))
                    .map(row -> row.getActor()).getOrElse(task.getOwner());
            default -> "";
        };
    }

    private void apply(TaskInfo task, ApprovalCmd cmd, String target) {
        final String id = task.getId();
        final String pid = task.getProcessInstanceId();
        switch (cmd.action()) {
            case "claim" -> tasks.claim(id, WorkflowIdentity.user());
            case "unclaim" -> tasks.unclaim(id);
            case "transfer" -> tasks.assign(id, target);
            case "delegate", "addSign" -> tasks.delegate(id, target);
            case "resolve", "signed" -> returnTask(task, target, cmd.variables());
            case "approve" -> {
                final var complete = new CompleteTaskCmd();
                final var variables = new HashMap<>(Option.of(cmd.variables()).getOrElse(Map.of()));
                variables.put("action", "approve");
                complete.setTaskId(id);
                complete.setVariables(variables);
                complete.setComment(cmd.comment());
                forms.completeTask(complete);
            }
            case "return" -> instances.moveBack(pid, task.getTaskDefinitionKey(), cmd.node());
            case "reject" -> instances.delete(pid, "reject");
            case "copy" -> { }
            default -> throw new BaseException("不支持的审批操作");
        }
    }

    private void returnTask(TaskInfo task, String actor, Map<String, Object> variables) {
        forms.resolveTask(task.getId(), variables);
        // 引擎保留首次委派的 owner，转办后应归还给本次委派或加签的发起人。
        if (!Objects.equals(task.getOwner(), actor)) {
            tasks.assign(task.getId(), actor);
        }
    }

    private void removeSign(String id, ApprovalCmd cmd) {
        final String actor = WorkflowIdentity.user();
        final var row = journal.assignment(id)
                .filter(log -> "addSign".equals(log.getAction()) && actor.equals(log.getActor()))
                .getOrElseThrow(() -> new BaseException("只能撤回本人发起且尚未办结的加签"));
        final var instance = access.instance(row.getProcessInstanceId());
        final var task = tasks.getActiveTasks(instance.getId()).stream()
                .filter(t -> id.equals(t.getId()) && row.getTarget().equals(t.getAssignee()))
                .filter(t -> Boolean.TRUE.equals(t.getPending())).findFirst()
                .orElseThrow(() -> new BaseException("加签任务已经变更"));
        returnTask(task, actor, Map.of());
        journal.record(instance, task, "removeSign", actor, cmd.comment());
    }

    @Transactional(rollbackFor = Exception.class)
    public void remind(String id) {
        final var instance = initiated(id);
        final var current = tasks.getActiveTasks(id).stream().filter(t -> StringUtils.hasText(t.getAssignee())).toList();
        if (current.isEmpty()) {
            throw new BaseException("没有已认领的待办任务");
        }
        current.forEach(task -> {
            journal.send(task, task.getAssignee(), "remind", "发起人催办 · " + task.getName());
            journal.record(instance, task, "remind", task.getAssignee(), "");
        });
    }

    @Transactional(rollbackFor = Exception.class)
    public void withdraw(String id, String reason) {
        final var instance = initiated(id);
        final var current = tasks.getActiveTasks(id);
        instances.delete(id, "withdraw");
        journal.record(instance, TaskInfo.builder().processInstanceId(id).name("发起人撤回").build(),
                "withdraw", "", reason);
        current.forEach(task -> journal.send(task, task.getAssignee(), "withdraw", "申请已撤回 · " + task.getName()));
    }

    private HistoricProcessInstanceInfo initiated(String id) {
        final var instance = access.instance(id);
        final String actor = WorkflowIdentity.user();
        if ((!actor.equals(instance.getStartUserId()) && !actor.equals(instance.getInitiator()))
                || instance.getEndTime() != null || "SUSPENDED".equals(instance.getState())) {
            throw new BaseException("仅发起人可以操作进行中的申请");
        }
        return instance;
    }
}
