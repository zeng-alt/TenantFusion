package com.github.zeng.alt.workflow.mapper;

import com.github.zeng.alt.camunda.engine.api.history.HistoricProcessInstanceInfo;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 历史列表与详情对外使用相同的状态和展示标识。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class WorkflowHistoryMapperTest {

    @ParameterizedTest
    @CsvSource({
            "ACTIVE, active, running",
            "SUSPENDED, suspended, suspended",
            "COMPLETED, completed, completed",
            "EXTERNALLY_TERMINATED, deleted, terminated",
            "INTERNALLY_TERMINATED, deleted, terminated"
    })
    void mapsEngineStateWithoutInferringItFromEndTime(String engineState, String state, String status) {
        final var instance = HistoricProcessInstanceInfo.builder().state(engineState).build();
        final var view = new WorkflowHistoryMapperImpl().toProcessInstanceVO(instance);
        assertThat(view.getState()).isEqualTo(state);
        assertThat(view.getStatus()).isEqualTo(status);
    }
}
