package com.github.zeng.alt.workflow.controller;

import com.github.zeng.alt.api.rest.PageRestResponse;
import com.github.zeng.alt.api.rest.RestResponse;
import com.github.zeng.alt.log.BusinessType;
import com.github.zeng.alt.log.Log;
import com.github.zeng.alt.workflow.model.*;
import com.github.zeng.alt.workflow.service.TaskService;
import com.github.zeng.alt.workflow.service.impl.ApprovalService;
import com.github.zeng.alt.workflow.service.impl.WorkflowAccessService;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.apachecommons.CommonsLog;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 用户任务控制器
 *
 * @author zengAlt
 */
@CommonsLog
@Tag(name = "用户任务")
@RestController
@RequestMapping("/v1/workflow/tasks")
@RequiredArgsConstructor
public class WorkflowTaskController {

    private final TaskService taskService;
    private final ApprovalService approvals;
    private final WorkflowAccessService access;

    @Operation(summary = "分页查询任务")
    @GetMapping
    public PageRestResponse<TaskVO> list(@Valid @ModelAttribute TaskQuery query) {
        query.setUserId(access.currentUser());
        query.setTenantId(TenantContextHolder.getTenantId());
        return taskService.queryTasks(query);
    }

    @Operation(summary = "获取任务详情")
    @GetMapping("/{id}")
    public RestResponse<TaskVO> detail(@PathVariable String id) {
        access.active(id);
        return RestResponse.success(taskService.getTask(id));
    }

    @Operation(summary = "获取任务表单定义")
    @GetMapping("/{id}/forms")
    public RestResponse<List<TaskFormDefinitionVO>> forms(@PathVariable String id) {
        access.active(id);
        return RestResponse.success(taskService.getTaskForms(id));
    }

    @Operation(summary = "签收/认领任务")
    @PostMapping("/{id}/claim")
    @Log(title = "认领任务", businessType = BusinessType.UPDATE)
    public RestResponse<Void> claim(
            @PathVariable String id,
            @RequestBody(required = false) ClaimTaskCmd cmd) {
        approvals.execute(id, new ApprovalCmd("claim", "", null, null, null));
        return RestResponse.success();
    }

    @Operation(summary = "取消认领")
    @PostMapping("/{id}/unclaim")
    @Log(title = "取消认领任务", businessType = BusinessType.UPDATE)
    public RestResponse<Void> unclaim(@PathVariable String id) {
        approvals.execute(id, new ApprovalCmd("unclaim", "", null, null, null));
        return RestResponse.success();
    }

    @Operation(summary = "完成任务")
    @PostMapping("/complete")
    @Log(title = "完成任务", businessType = BusinessType.UPDATE, excludeParamNames = "variables")
    public RestResponse<Void> complete(@Valid @RequestBody CompleteTaskCmd cmd) {
        final Object action = cmd.getVariables() == null ? null : cmd.getVariables().get("action");
        approvals.execute(cmd.getTaskId(), new ApprovalCmd(
                "reject".equals(action) ? "reject" : "approve", cmd.getComment(), null, null, cmd.getVariables()));
        return RestResponse.success();
    }

    @Operation(summary = "委派任务")
    @PostMapping("/{id}/delegate")
    @Log(title = "委派任务", businessType = BusinessType.UPDATE)
    public RestResponse<Void> delegate(
            @PathVariable String id,
            @Valid @RequestBody DelegateTaskCmd cmd) {
        approvals.execute(id, new ApprovalCmd("delegate", "", cmd.getUserId(), null, null));
        return RestResponse.success();
    }

    @Operation(summary = "解决委派任务（被委派人处理完成回退）")
    @PostMapping("/{id}/resolve")
    @Log(title = "解决委派任务", businessType = BusinessType.UPDATE, isSaveRequestData = false)
    public RestResponse<Void> resolve(
            @PathVariable String id,
            @RequestBody(required = false) Map<String, Object> variables) {
        approvals.execute(id, new ApprovalCmd("resolve", "", null, null, variables));
        return RestResponse.success();
    }

    @Operation(summary = "分配任务办理人")
    @PostMapping("/{id}/assign")
    @Log(title = "分配任务办理人", businessType = BusinessType.UPDATE)
    public RestResponse<Void> assign(
            @PathVariable String id,
            @Parameter(description = "目标用户ID") @RequestParam String userId) {
        approvals.execute(id, new ApprovalCmd("transfer", "", userId, null, null));
        return RestResponse.success();
    }

    @Operation(summary = "获取任务批注列表")
    @GetMapping("/{id}/comments")
    public PageRestResponse<TaskCommentVO> comments(
            @PathVariable String id,
            @Valid @ModelAttribute WorkflowPageQuery.LegacyQuery query) {
        final var pagination = query.toPageQuery();
        access.participant(taskService.getTask(id).getProcessInstanceId());
        return taskService.getComments(id, pagination.getPageNo(), pagination.getPageSize());
    }

    @Operation(summary = "添加任务批注")
    @PostMapping("/{id}/comments")
    @Log(title = "新增任务批注", businessType = BusinessType.INSERT)
    public RestResponse<Void> addComment(
            @PathVariable String id,
            @Parameter(description = "流程实例ID") @RequestParam(required = false) String processInstanceId,
            @RequestBody String message) {
        taskService.addComment(id, access.active(id).getProcessInstanceId(), message);
        return RestResponse.success();
    }
}
