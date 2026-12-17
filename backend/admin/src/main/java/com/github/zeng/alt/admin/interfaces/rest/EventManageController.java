package com.github.zeng.alt.admin.interfaces.rest;

import com.github.zeng.alt.admin.infrastructure.event.EventServiceVO;
import com.github.zeng.alt.admin.infrastructure.event.PlatformEventService;
import com.github.zeng.alt.api.rest.RestResponse;
import com.github.zeng.alt.api.rest.PageRestResponse;
import com.github.zeng.alt.event.jdbc.EventDetailVO;
import com.github.zeng.alt.event.jdbc.EventKind;
import com.github.zeng.alt.event.jdbc.EventPageQuery;
import com.github.zeng.alt.event.jdbc.EventRecordVO;
import com.github.zeng.alt.event.jdbc.EventSourceVO;
import com.github.zeng.alt.log.BusinessType;
import com.github.zeng.alt.log.Log;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 平台管理员事件管理接口，保留宿主已有响应包装。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RestController
@RequestMapping("/v1/events")
@Tag(name = "事件管理")
@RequiredArgsConstructor
public class EventManageController {
    private final PlatformEventService service;

    @GetMapping("/services")
    public RestResponse<List<EventServiceVO>> listServices() {
        return RestResponse.success(service.listServices());
    }

    @GetMapping("/{source}/source")
    public RestResponse<EventSourceVO> getSource(@PathVariable String source) {
        return service.getSource(source).fold(RestResponse::fail, RestResponse::success);
    }

    @PostMapping("/{source}/search")
    public PageRestResponse<EventRecordVO> page(@PathVariable String source, @Valid @RequestBody EventPageQuery query) {
        return service.page(source, query).fold(message -> {
            final var response = PageRestResponse.<EventRecordVO>of(query.pageSize(), query.pageNo());
            response.code(RestResponse.FAIL_CODE).message(message);
            return response;
        }, page -> page);
    }

    @PostMapping("/{source}/statistics")
    public RestResponse<Map<String, Long>> countByStatus(
            @PathVariable String source, @Valid @RequestBody EventPageQuery query
    ) {
        return service.countByStatus(source, query).fold(RestResponse::fail, RestResponse::success);
    }

    @GetMapping("/{source}/{kind}/{id}")
    public RestResponse<EventDetailVO> getDetail(
            @PathVariable String source, @PathVariable EventKind kind, @PathVariable String id
    ) {
        return service.getDetail(source, kind, id).fold(RestResponse::fail, RestResponse::success);
    }

    @PostMapping("/{source}/{kind}/{id}/retry")
    @Log(title = "重试事件", businessType = BusinessType.OTHER)
    public RestResponse<Boolean> retry(
            @PathVariable String source, @PathVariable EventKind kind, @PathVariable String id
    ) {
        return service.retry(source, kind, id).fold(RestResponse::fail, RestResponse::success);
    }
}
