package com.github.zeng.alt.event.jdbc;

import com.github.zeng.alt.api.rest.RestResponse;
import com.github.zeng.alt.api.rest.PageRestResponse;
import com.github.zeng.alt.feign.api.ServiceCall;
import com.github.zeng.alt.feign.api.ServiceCallMode;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import java.util.Map;

/**
 * 仅供可信内部服务使用的事件查询契约。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@ServiceCall(mode = ServiceCallMode.SERVICE)
public interface EventManagementApi {
    @GetMapping("/internal/events/source")
    EventSourceVO getSource();

    @PostMapping("/internal/events/search")
    PageRestResponse<EventRecordVO> page(@Valid @RequestBody EventPageQuery query);

    @PostMapping("/internal/events/statistics")
    Map<String, Long> countByStatus(@Valid @RequestBody EventPageQuery query);

    @GetMapping("/internal/events/{kind}/{id}")
    EventDetailVO getDetail(@PathVariable("kind") EventKind kind, @PathVariable("id") String id);

    @PostMapping("/internal/events/{kind}/{id}/retry")
    RestResponse<Boolean> retry(@PathVariable("kind") EventKind kind, @PathVariable("id") String id);
}
