package com.github.zeng.alt.event.jdbc;

import com.github.zeng.alt.api.rest.RestResponse;
import com.github.zeng.alt.api.rest.PageRestResponse;
import com.github.zeng.alt.feign.api.ServiceCall;
import com.github.zeng.alt.feign.api.ServiceCallMode;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import java.util.Map;

/**
 * 内部事件端点，只接受公共服务凭据，不直接向用户开放。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RestController
@ServiceCall(mode = ServiceCallMode.SERVICE)
@RequiredArgsConstructor
public class EventManagementEndpoint implements EventManagementApi {
    private final EventManagementService service;
    private final EventSourceVO source;

    @Override
    public EventSourceVO getSource() {
        return source;
    }

    @Override
    public PageRestResponse<EventRecordVO> page(EventPageQuery query) {
        return service.page(query);
    }

    @Override
    public Map<String, Long> countByStatus(EventPageQuery query) {
        return service.countByStatus(query);
    }

    @Override
    public EventDetailVO getDetail(EventKind kind, String id) {
        return service.getDetail(kind, id)
                .getOrElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "事件记录不存在"));
    }

    @Override
    public RestResponse<Boolean> retry(EventKind kind, String id) {
        return service.retry(kind, id).fold(RestResponse::fail, RestResponse::success);
    }
}
