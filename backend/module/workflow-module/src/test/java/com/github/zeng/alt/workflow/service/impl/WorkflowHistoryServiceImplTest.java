package com.github.zeng.alt.workflow.service.impl;

import com.github.zeng.alt.api.rest.PageRestResponse;
import com.github.zeng.alt.camunda.engine.api.history.HistoricProcessInstanceInfo;
import com.github.zeng.alt.camunda.engine.api.history.HistoryApi;
import com.github.zeng.alt.camunda.engine.api.task.TaskApi;
import com.github.zeng.alt.camunda.engine.api.task.TaskInfo;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import com.github.zeng.alt.workflow.mapper.WorkflowHistoryMapper;
import com.github.zeng.alt.workflow.model.HistoricProcessInstanceQuery;
import com.github.zeng.alt.workflow.model.HistoricProcessInstanceVO;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 历史流程分页补充当前任务。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class WorkflowHistoryServiceImplTest {

    @Test
    void groupsActiveTasksOnlyForRunningInstances() {
        final var history = mock(HistoryApi.class);
        final var tasks = mock(TaskApi.class);
        final var mapper = mock(WorkflowHistoryMapper.class);
        final var service = new WorkflowHistoryServiceImpl(history, tasks, mock(), mapper, mock(), mock(), mock());
        final var a = HistoricProcessInstanceInfo.builder().id("a").build();
        final var b = HistoricProcessInstanceInfo.builder().id("b").build();
        final var c = HistoricProcessInstanceInfo.builder().id("c").build();
        when(history.queryProcessInstances(any())).thenReturn(PageRestResponse.of(List.of(a, b, c), 3L, 20, 1));
        when(mapper.toProcessInstanceVO(any())).thenAnswer(call -> {
            final var vo = HistoricProcessInstanceVO.builder().build();
            vo.setId(call.<HistoricProcessInstanceInfo>getArgument(0).getId());
            if ("c".equals(vo.getId())) {
                vo.setEndTime(LocalDateTime.now());
            }
            return vo;
        });
        final var ids = List.of("a", "b");
        when(tasks.listActiveTasks(ids, "demo")).thenReturn(List.of(
                TaskInfo.builder().processInstanceId("a").name("申请").assignee("u").build(),
                TaskInfo.builder().processInstanceId("a").name("复核").assignee("u").build()));
        TenantContextHolder.setTenantId("demo");
        try {
            final var page = service.queryHistoricInstances(new HistoricProcessInstanceQuery()).getData().getPageData();
            assertThat(page).extracting("currentTaskName").containsExactly("申请、复核", "", null);
            assertThat(page).extracting("currentAssignee").containsExactly("u", "", null);
            verify(tasks).listActiveTasks(ids, "demo");
            verify(tasks, never()).getActiveTasks(any());
        } finally {
            TenantContextHolder.clear();
        }
    }
}
