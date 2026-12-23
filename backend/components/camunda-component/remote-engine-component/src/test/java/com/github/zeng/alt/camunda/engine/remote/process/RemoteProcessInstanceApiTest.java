package com.github.zeng.alt.camunda.engine.remote.process;

import org.camunda.community.rest.client.api.ProcessInstanceApiClient;
import org.camunda.community.rest.client.model.ProcessInstanceModificationDto;
import org.camunda.community.rest.client.model.ProcessInstanceModificationInstructionDto.TypeEnum;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * 远程退回需先激活目标再取消当前节点，避免流程提前结束。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class RemoteProcessInstanceApiTest {
    @Test
    void startsTargetBeforeCancellingCurrentActivity() {
        final var client = mock(ProcessInstanceApiClient.class);
        new RemoteProcessInstanceApi(client).moveBack("instance", "review", "edit");
        final var request = ArgumentCaptor.forClass(ProcessInstanceModificationDto.class);
        verify(client).modifyProcessInstance(eq("instance"), request.capture());
        assertThat(request.getValue().getInstructions()).satisfiesExactly(
                start -> {
                    assertThat(start.getType()).isEqualTo(TypeEnum.START_BEFORE_ACTIVITY);
                    assertThat(start.getActivityId()).isEqualTo("edit");
                },
                cancel -> {
                    assertThat(cancel.getType()).isEqualTo(TypeEnum.CANCEL);
                    assertThat(cancel.getActivityId()).isEqualTo("review");
                }
        );
    }
}
