package com.github.zeng.alt.workflow.service.impl;

import com.github.zeng.alt.api.rest.PageRestResponse;
import com.github.zeng.alt.camunda.engine.api.process.ProcessInformation;
import com.github.zeng.alt.camunda.engine.api.process.ProcessInstanceApi;
import com.github.zeng.alt.camunda.engine.api.process.ProcessInstanceInfo;
import com.github.zeng.alt.camunda.engine.api.process.ProcessInstanceQuery;
import com.github.zeng.alt.camunda.engine.api.process.StartByDefinitionCmd;
import com.github.zeng.alt.camunda.engine.api.process.StartProcessApi;
import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.security.api.AuthHelper;
import com.github.zeng.alt.security.data.DataPermissionTemplate;
import com.github.zeng.alt.security.data.annotation.DataPermission;
import com.github.zeng.alt.security.data.model.DataPermissionQuery;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import com.github.zeng.alt.workflow.model.ProcessInstanceVO;
import com.github.zeng.alt.workflow.model.StartProcessCmd;
import com.github.zeng.alt.workflow.service.ProcessInstanceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.apachecommons.CommonsLog;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;

/**
 * 流程实例服务实现
 *
 * @author zengAlt
 */
@CommonsLog
@Service
@RequiredArgsConstructor
public class ProcessInstanceServiceImpl implements ProcessInstanceService {

    private final ProcessInstanceApi processInstanceApi;
    private final StartProcessApi startProcessApi;
    private final DataPermissionTemplate dataPermission;
    private final AssignmentService assignments;
    private final AuthHelper auth;
    private final ApprovalService approvals;

    @Override
    @DataPermission(resource = ProcessInstanceVO.class, applyFilter = false)
    public PageRestResponse<ProcessInstanceVO> queryInstances(
            com.github.zeng.alt.workflow.model.ProcessInstanceQuery q) {
        final var scope = scope();
        final var conditions = ProcessInstanceOwnership.conditions(scope);
        if ((!scope.all() && conditions.isEmpty())
                || (StringUtils.hasText(q.getTenantId()) && !scope.tenant().equals(q.getTenantId()))) {
            return PageRestResponse.of(List.of(), 0L, q.getPageSize(), q.getPageNo());
        }
        PageRestResponse<ProcessInstanceInfo> page = processInstanceApi.query(ProcessInstanceQuery.builder()
                .processDefinitionKey(q.getProcessDefinitionKey())
                .businessKey(q.getBusinessKey())
                .suspended(q.getSuspended())
                .tenantId(scope.tenant())
                .anyVariableMatches(conditions)
                .pageNo(q.getPageNo())
                .pageSize(q.getPageSize())
                .build());
        List<ProcessInstanceVO> vos = page.getData().getPageData().stream().map(this::toVO).toList();
        return PageRestResponse.of(vos, page.getData().getTotal(), q.getPageSize(), q.getPageNo());
    }

    @Override
    @DataPermission(resource = ProcessInstanceVO.class, applyFilter = false)
    public ProcessInstanceVO getInstance(String id) {
        return toVO(requireVisibleInstance(id));
    }

    private DataPermissionQuery scope() {
        return dataPermission.resource(ProcessInstanceOwnership.RESOURCE)
                .get().getOrElseThrow(AccessDeniedException::new);
    }

    private ProcessInstanceInfo requireVisibleInstance(String id) {
        final var scope = scope();
        final var conditions = ProcessInstanceOwnership.conditions(scope);
        if (!StringUtils.hasText(id) || (!scope.all() && conditions.isEmpty())) {
            throw new AccessDeniedException("流程实例不存在或不可见");
        }
        final var query = ProcessInstanceQuery.builder()
                .processInstanceId(id)
                .tenantId(scope.tenant())
                .anyVariableMatches(conditions)
                .pageSize(1)
                .build();
        return processInstanceApi.query(query).getData().getPageData().stream().findFirst()
                .orElseThrow(() -> new AccessDeniedException("流程实例不存在或不可见"));
    }

    @Override
    public ProcessInstanceVO startProcess(StartProcessCmd cmd) {
        ProcessInformation info = startProcessApi.startByDefinition(StartByDefinitionCmd.builder()
                .processDefinitionKey(cmd.getProcessDefinitionKey())
                .businessKey(cmd.getBusinessKey())
                .variables(assignments.variables(cmd.getVariables()))
                .initiator(UserContextHolder.getUsername())
                .tenantId(TenantContextHolder.getTenantId())
                .build());
        log.info("启动流程实例: " + info.getInstanceId() + ", 定义: " + cmd.getProcessDefinitionKey()
                + ", 发起人: " + UserContextHolder.getUsername());
        return toVO(processInstanceApi.get(info.getInstanceId()));
    }

    @Override
    public void suspendInstance(String id) {
        processInstanceApi.suspend(id);
        log.info("挂起流程实例: " + id);
    }

    @Override
    public void activateInstance(String id) {
        processInstanceApi.activate(id);
        log.info("激活流程实例: " + id);
    }

    @Override
    public void deleteInstance(String id, String reason) {
        if (!auth.hasAdmin()) {
            approvals.withdraw(id, reason);
            return;
        }
        processInstanceApi.delete(id, reason);
        log.info("删除流程实例: " + id + ", 原因: " + reason);
    }

    @Override
    @DataPermission(resource = ProcessInstanceVO.class, applyFilter = false)
    public Map<String, Object> getVariables(String id) {
        return processInstanceApi.getVariables(requireVisibleInstance(id).getId());
    }

    @Override
    public void setVariables(String id, Map<String, Object> variables) {
        ProcessInstanceOwnership.checkVariables(variables);
        processInstanceApi.setVariables(id, variables);
        log.info("设置流程变量: " + id);
    }

    private ProcessInstanceVO toVO(ProcessInstanceInfo info) {
        if (info == null) {
            return null;
        }
        return ProcessInstanceVO.builder()
                .id(info.getId())
                .businessKey(info.getBusinessKey())
                .processDefinitionId(info.getProcessDefinitionId())
                .processDefinitionKey(info.getProcessDefinitionKey())
                .processDefinitionName(info.getProcessDefinitionName())
                .processDefinitionVersion(info.getProcessDefinitionVersion())
                .suspended(info.getSuspended())
                .ended(info.getEnded())
                .tenantId(info.getTenantId())
                .build();
    }
}
