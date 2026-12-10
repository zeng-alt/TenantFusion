package com.github.zeng.alt.admin.infrastructure.event;

import com.github.zeng.alt.api.rest.RestResponse;
import com.github.zeng.alt.api.rest.PageRestResponse;
import com.github.zeng.alt.event.jdbc.EventKind;
import com.github.zeng.alt.event.jdbc.EventManagementApi;
import com.github.zeng.alt.event.jdbc.EventManagementService;
import com.github.zeng.alt.event.jdbc.EventPageQuery;
import com.github.zeng.alt.event.jdbc.EventSourceVO;
import io.vavr.control.Either;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 平台事件来源选择与远端失败处理。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class PlatformEventServiceTest {
    private final EventManagementService local = mock(EventManagementService.class);
    private final EventManagementApi workflow = mock(EventManagementApi.class);
    private final EventSourceVO source = new EventSourceVO("admin", "event_admin", "event_admin.event_publication", "event_admin.outbox_record");
    private final EventPageQuery query = new EventPageQuery("", "", "", null, null, 1, 20);
    private final PlatformEventService service = new PlatformEventService(local, source,
            new EventRemoteTemplate(Map.of("workflow", workflow)), new EventManagementProperties());

    @Test
    void accessesExactlyTheSelectedSource() {
        final var page = PageRestResponse.<com.github.zeng.alt.event.jdbc.EventRecordVO>of(List.of(), 0, 20, 1);
        when(local.page(query)).thenReturn(page);
        assertThat(service.page("local", query).get()).isSameAs(page);
        assertThat(service.getSource("local").get()).isSameAs(source);
        verifyNoInteractions(workflow);
        when(workflow.page(query)).thenReturn(page);
        assertThat(service.page("workflow", query).get()).isSameAs(page);
        verify(workflow).page(query);
    }

    @Test
    void preservesRemoteFailuresInsteadOfReturningAnEmptySuccessfulPage() {
        when(workflow.page(query)).thenThrow(new IllegalStateException("private connection details"));
        assertThat(service.page("workflow", query).getLeft()).contains("workflow").doesNotContain("private");
        assertThat(service.page("unknown", query).getLeft()).isEqualTo("未配置该事件服务");
        verifyNoInteractions(local);
    }

    @Test
    void preservesTheOwningServicesRetryDecision() {
        when(workflow.retry(EventKind.OUTBOX, "id")).thenReturn(RestResponse.fail("仅允许重试失败记录"));
        assertThat(service.retry("workflow", EventKind.OUTBOX, "id").getLeft()).isEqualTo("仅允许重试失败记录");
        when(local.retry(EventKind.MODULITH, "id")).thenReturn(Either.right(true));
        assertThat(service.retry("local", EventKind.MODULITH, "id").get()).isTrue();
    }
}
