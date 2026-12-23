package com.github.zeng.alt.camunda.engine.api.history;

import com.github.zeng.alt.api.rest.PageRestResponse;

import java.util.List;

/**
 * 历史数据 API
 * <p>
 * 覆盖嵌入式 HistoryService 的查询能力。发起人字段由各实现统一推导。
 *
 * @author zengAlt
 */
public interface HistoryApi {

    /**
     * 分页查询历史流程实例
     */
    PageRestResponse<HistoricProcessInstanceInfo> queryProcessInstances(HistoricProcessInstanceQuery query);

    /**
     * 查询历史流程实例详情
     */
    HistoricProcessInstanceInfo getProcessInstance(String processInstanceId);

    /**
     * 分页查询历史任务
     */
    default PageRestResponse<HistoricTaskInfo> queryTasks(
            String assignee, String processInstanceId, Boolean finished, int pageNo, int pageSize
    ) {
        return queryTasks(new TaskHistoryQuery(null, assignee, processInstanceId, finished), pageNo, pageSize);
    }

    PageRestResponse<HistoricTaskInfo> queryTasks(TaskHistoryQuery query, int pageNo, int pageSize);

    /**
     * 查询流程实例的历史活动（按开始时间正序）
     */
    List<HistoricTaskInfo> completedBy(String tenant, String user, int offset, int limit);

    List<HistoricActivityInfo> activities(String processInstanceId);

    /**
     * 分页查询历史变量
     */
    PageRestResponse<HistoricVariableInfo> queryVariables(String processInstanceId, String variableName,
                                                          int pageNo, int pageSize);

    /**
     * 查询流程实例的全部历史变量
     */
    List<HistoricVariableInfo> variables(String processInstanceId);

    /** 按本页流程实例 ID 批量读取历史记录，空集合不发起查询。 */
    List<HistoricProcessInstanceInfo> listProcessInstances(List<String> processInstanceIds, String tenantId);
}
