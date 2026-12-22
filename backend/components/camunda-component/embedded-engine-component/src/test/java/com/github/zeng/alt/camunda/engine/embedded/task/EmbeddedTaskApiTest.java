package com.github.zeng.alt.camunda.engine.embedded.task;

import com.github.zeng.alt.camunda.engine.api.task.TaskQuery;
import com.github.zeng.alt.camunda.engine.embedded.history.EmbeddedHistoryApi;
import org.junit.jupiter.api.Test;
import org.operaton.bpm.engine.HistoryService;
import org.operaton.bpm.engine.RepositoryService;
import org.operaton.bpm.engine.RuntimeService;
import org.operaton.bpm.engine.TaskService;
import org.operaton.bpm.engine.history.HistoricProcessInstanceQuery;
import org.operaton.bpm.engine.history.HistoricTaskInstance;
import org.operaton.bpm.engine.history.HistoricTaskInstanceQuery;
import org.operaton.bpm.engine.repository.ProcessDefinitionQuery;
import org.operaton.bpm.engine.runtime.ProcessInstanceQuery;
import org.operaton.bpm.engine.task.Task;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * EmbeddedTaskApi 行为回归测试。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class EmbeddedTaskApiTest {
    @Test
    void scopesCandidatesAndLoadsRelatedRecordsOncePerPage() {
        final var tasks = mock(TaskService.class);
        final var runtime = mock(RuntimeService.class);
        final var repository = mock(RepositoryService.class);
        final var api = new EmbeddedTaskApi(tasks, runtime, repository, mock(HistoryService.class));
        final var query = mock(org.operaton.bpm.engine.task.TaskQuery.class, RETURNS_SELF);
        when(tasks.createTaskQuery()).thenReturn(query);
        final var task = mock(Task.class);
        when(task.getProcessInstanceId()).thenReturn("p");
        when(task.getProcessDefinitionId()).thenReturn("d");
        when(query.listPage(0, 10)).thenReturn(List.of(task, task));
        final var instances = mock(ProcessInstanceQuery.class, RETURNS_SELF);
        final var definitions = mock(ProcessDefinitionQuery.class, RETURNS_SELF);
        when(runtime.createProcessInstanceQuery()).thenReturn(instances);
        when(repository.createProcessDefinitionQuery()).thenReturn(definitions);
        api.query(TaskQuery.builder().tenantId("t").userId("u").build());
        verify(query).tenantIdIn("t");
        verify(query).taskAssignee("u");
        verify(query).taskCandidateUser("u");
        verify(instances).processInstanceIds(Set.of("p"));
        verify(definitions).processDefinitionIdIn("d");
    }

    @Test
    void returnsHistoricTaskWhenRuntimeTaskIsGone() {
        final var tasks = mock(TaskService.class);
        final var history = mock(HistoryService.class);
        final var query = mock(org.operaton.bpm.engine.task.TaskQuery.class, RETURNS_SELF);
        when(tasks.createTaskQuery()).thenReturn(query);
        final var historic = mock(HistoricTaskInstance.class);
        when(historic.getId()).thenReturn("old");
        final var past = mock(HistoricTaskInstanceQuery.class, RETURNS_SELF);
        when(history.createHistoricTaskInstanceQuery()).thenReturn(past);
        when(past.singleResult()).thenReturn(historic);
        final var api = new EmbeddedTaskApi(tasks, mock(RuntimeService.class), mock(RepositoryService.class), history);
        assertThat(api.get("old").getId()).isEqualTo("old");
        verify(past).taskId("old");
    }

    @Test
    void batchesBothLookupsAndScopesThemToTheTenant() {
        final var tasks = mock(TaskService.class);
        final var history = mock(HistoryService.class);
        final var past = mock(HistoricProcessInstanceQuery.class, RETURNS_SELF);
        final var active = mock(org.operaton.bpm.engine.task.TaskQuery.class, RETURNS_SELF);
        when(tasks.createTaskQuery()).thenReturn(active);
        when(history.createHistoricProcessInstanceQuery()).thenReturn(past);
        final var api = new EmbeddedTaskApi(tasks, mock(), mock(), history);
        final var instances = new EmbeddedHistoryApi(history);
        final var ids = List.of("p1", "p2");
        api.listActiveTasks(List.of(), "demo");
        instances.listProcessInstances(List.of(), "demo");
        api.listActiveTasks(ids, "demo");
        instances.listProcessInstances(ids, "demo");
        verify(active).active();
        verify(active).processInstanceIdIn("p1", "p2");
        verify(active).tenantIdIn("demo");
        verify(active).list();
        verify(past).processInstanceIds(Set.copyOf(ids));
        verify(past).tenantIdIn("demo");
        verify(past).list();
    }
}
