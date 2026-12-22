package com.github.zeng.alt.camunda.engine.remote.task;

import com.github.zeng.alt.camunda.engine.api.task.TaskQuery;
import com.github.zeng.alt.camunda.engine.remote.history.RemoteHistoryApi;
import feign.FeignException;
import feign.Request;
import feign.Response;
import org.camunda.community.rest.client.api.HistoryApiClient;
import org.camunda.community.rest.client.api.TaskApiClient;
import org.camunda.community.rest.client.model.CountResultDto;
import org.camunda.community.rest.client.model.HistoricProcessInstanceQueryDto;
import org.camunda.community.rest.client.model.HistoricTaskInstanceDto;
import org.camunda.community.rest.client.model.HistoricTaskInstanceQueryDto;
import org.camunda.community.rest.client.model.TaskQueryDto;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * RemoteTaskApi 行为回归测试。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class RemoteTaskApiTest {
    private final TaskApiClient tasks = mock(TaskApiClient.class);
    private final HistoryApiClient history = mock(HistoryApiClient.class);
    private final RemoteTaskApi api = new RemoteTaskApi(tasks, history);

    @Test
    void scopesTenantAndCombinesAssigneeAndCandidateWithOr() {
        final var count = new CountResultDto();
        count.setCount(0L);
        when(tasks.queryTasksCount(any())).thenReturn(ResponseEntity.ok(count));
        when(tasks.queryTasks(eq(0), eq(10), any())).thenReturn(ResponseEntity.ok(List.of()));
        api.query(TaskQuery.builder().tenantId("t").userId("u").build());
        final var query = ArgumentCaptor.forClass(TaskQueryDto.class);
        verify(tasks).queryTasksCount(query.capture());
        assertThat(query.getValue().getTenantIdIn()).containsExactly("t");
        assertThat(query.getValue().getAssignee()).isNull();
        final var or = query.getValue().getOrQueries().getFirst();
        assertThat(or.getCandidateUser()).isEqualTo("u");
        assertThat(or.getAssignee()).isEqualTo("u");
    }

    @Test
    void returnsHistoricTaskWhenRuntimeTaskIsGone() {
        final var request = Request.create(Request.HttpMethod.GET, "/task/old", Map.of(), null, null, null);
        final var missing = Response.builder().request(request).status(404).build();
        when(tasks.getTask("old")).thenThrow(FeignException.errorStatus("getTask", missing));
        final var old = new HistoricTaskInstanceDto();
        old.setId("old");
        when(history.queryHistoricTaskInstances(eq(0), eq(1), any())).thenReturn(ResponseEntity.ok(List.of(old)));
        assertThat(api.get("old").getId()).isEqualTo("old");
        final var query = ArgumentCaptor.forClass(HistoricTaskInstanceQueryDto.class);
        verify(history).queryHistoricTaskInstances(eq(0), eq(1), query.capture());
        assertThat(query.getValue().getTaskId()).isEqualTo("old");
    }

    @Test
    void batchesBothLookupsAndScopesThemToTheTenant() {
        final var ids = List.of("p1", "p2");
        final var instances = new RemoteHistoryApi(history);
        when(tasks.queryTasks(eq(0), eq(Integer.MAX_VALUE), any())).thenReturn(ResponseEntity.ok(List.of()));
        when(history.queryHistoricProcessInstances(eq(0), eq(2), any())).thenReturn(ResponseEntity.ok(List.of()));
        api.listActiveTasks(List.of(), "demo");
        instances.listProcessInstances(List.of(), "demo");
        api.listActiveTasks(ids, "demo");
        instances.listProcessInstances(ids, "demo");
        final var active = ArgumentCaptor.forClass(TaskQueryDto.class);
        verify(tasks).queryTasks(eq(0), eq(Integer.MAX_VALUE), active.capture());
        assertThat(active.getValue().getProcessInstanceIdIn()).isEqualTo(ids);
        assertThat(active.getValue().getTenantIdIn()).containsExactly("demo");
        assertThat(active.getValue().getActive()).isTrue();
        final var past = ArgumentCaptor.forClass(HistoricProcessInstanceQueryDto.class);
        verify(history).queryHistoricProcessInstances(eq(0), eq(2), past.capture());
        assertThat(past.getValue().getProcessInstanceIds()).isEqualTo(ids);
        assertThat(past.getValue().getTenantIdIn()).containsExactly("demo");
    }
}
