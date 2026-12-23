package com.github.zeng.alt.workflow.service.impl;

import com.github.zeng.alt.api.rest.PageRestResponse;
import com.github.zeng.alt.camunda.engine.api.process.ProcessInstanceApi;
import com.github.zeng.alt.camunda.engine.api.process.ProcessInstanceInfo;
import com.github.zeng.alt.camunda.engine.api.process.ProcessInstanceQuery;
import com.github.zeng.alt.camunda.engine.api.process.StartProcessApi;
import com.github.zeng.alt.security.data.model.DataPermissionQuery;
import io.vavr.control.Either;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 流程详情和变量必须与实例列表使用相同的数据范围。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class ProcessInstanceServiceImplTest {
    private final ProcessInstanceApi instances = mock(ProcessInstanceApi.class);

    private ProcessInstanceServiceImpl service(DataPermissionQuery scope) {
        return new ProcessInstanceServiceImpl(instances, mock(StartProcessApi.class), resource -> () -> Either.right(scope),
                mock(AssignmentService.class), mock(), mock());
    }

    @Test
    void blocksDetailAndVariablesWithoutScope() {
        final var service = service(new DataPermissionQuery("t1", "7", false, false, Set.of()));
        assertThatThrownBy(() -> service.getInstance("10")).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.getVariables("10")).isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(instances);
    }

    @Test
    void rejectsVariablesOutsideScopeBeforeReadingThem() {
        final var service = service(new DataPermissionQuery("t1", "7", false, true, Set.of(3L)));
        when(instances.query(any())).thenReturn(PageRestResponse.of(List.of(), 0L, 1, 1));
        assertThatThrownBy(() -> service.getVariables("10")).isInstanceOf(AccessDeniedException.class);
        verify(instances, never()).getVariables("10");
        final var query = ArgumentCaptor.forClass(ProcessInstanceQuery.class);
        verify(instances).query(query.capture());
        assertThat(query.getValue().getTenantId()).isEqualTo("t1");
        assertThat(query.getValue().getProcessInstanceId()).isEqualTo("10");
        assertThat(query.getValue().getAnyVariableMatches())
                .containsEntry(ProcessInstanceOwnership.OWNER, List.of("7"))
                .containsEntry(ProcessInstanceOwnership.DEPARTMENT, List.of(3L));
    }

    @Test
    void keepsTenantRestrictionForAll() {
        final var service = service(new DataPermissionQuery("t1", "7", true, false, Set.of()));
        final var instance = ProcessInstanceInfo.builder().id("10").tenantId("t1").build();
        when(instances.query(any())).thenReturn(PageRestResponse.of(List.of(instance), 1L, 1, 1));
        assertThat(service.getInstance("10").getId()).isEqualTo("10");
        final var query = ArgumentCaptor.forClass(ProcessInstanceQuery.class);
        verify(instances).query(query.capture());
        assertThat(query.getValue().getTenantId()).isEqualTo("t1");
    }
}
