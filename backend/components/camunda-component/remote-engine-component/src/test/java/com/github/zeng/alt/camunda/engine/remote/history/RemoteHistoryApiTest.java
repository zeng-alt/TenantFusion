package com.github.zeng.alt.camunda.engine.remote.history;

import com.github.zeng.alt.camunda.engine.api.history.HistoricProcessInstanceQuery;
import org.camunda.community.rest.client.api.HistoryApiClient;
import org.camunda.community.rest.client.model.CountResultDto;
import org.camunda.community.rest.client.model.HistoricProcessInstanceDto;
import org.camunda.community.rest.client.model.HistoricProcessInstanceQueryDto;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.http.ResponseEntity;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 验证远程历史查询的计数与分页共用精确状态条件。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class RemoteHistoryApiTest {

    @ParameterizedTest
    @CsvSource({
            "running, ACTIVE",
            "suspended, SUSPENDED",
            "completed, COMPLETED",
            "terminated, EXTERNALLY_TERMINATED",
            "terminated, INTERNALLY_TERMINATED"
    })
    void filtersOnEngineStateAndPreservesTenant(String state, HistoricProcessInstanceDto.StateEnum engineState) {
        final var client = mock(HistoryApiClient.class);
        final var count = new CountResultDto();
        count.setCount(1L);
        final var instance = new HistoricProcessInstanceDto();
        instance.setState(engineState);
        when(client.queryHistoricProcessInstancesCount(any())).thenReturn(ResponseEntity.ok(count));
        when(client.queryHistoricProcessInstances(eq(0), eq(10), any())).thenReturn(ResponseEntity.ok(List.of(instance)));

        final var query = HistoricProcessInstanceQuery.builder().tenantId("demo").state(state).build();
        final var page = new RemoteHistoryApi(client).queryProcessInstances(query).getData();
        final var filter = ArgumentCaptor.forClass(HistoricProcessInstanceQueryDto.class);
        verify(client).queryHistoricProcessInstancesCount(filter.capture());
        final var dto = filter.getValue();
        verify(client).queryHistoricProcessInstances(eq(0), eq(10), same(dto));
        assertThat(dto.getTenantIdIn()).containsExactly("demo");
        switch (state) {
            case "running" -> assertThat(dto.getActive()).isTrue();
            case "suspended" -> assertThat(dto.getSuspended()).isTrue();
            case "completed" -> assertThat(dto.getCompleted()).isTrue();
            case "terminated" -> assertThat(dto.getOrQueries()).singleElement().satisfies(or -> {
                assertThat(or.getExternallyTerminated()).isTrue();
                assertThat(or.getInternallyTerminated()).isTrue();
            });
        }
        assertThat(page.getPageData()).extracting(row -> row.getState()).containsExactly(engineState.name());
    }
}
