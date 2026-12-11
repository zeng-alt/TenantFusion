package com.github.zeng.alt.config.server.controller;

import com.github.zeng.alt.api.rest.PageQuery;
import com.github.zeng.alt.api.rest.RestResponse;
import com.github.zeng.alt.config.server.model.ConfigPageQuery;
import com.github.zeng.alt.config.server.model.ConfigPageVO;
import com.github.zeng.alt.config.server.service.ConfigQueryService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 系统参数查询入口。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RestController
@RequestMapping("/api/config/admin")
@RequiredArgsConstructor
public class ConfigQueryController {
    private final ConfigQueryService service;

    @GetMapping("/configs")
    public RestResponse<ConfigPageVO> page(
            @Valid @ModelAttribute ConfigPageQuery query,
            @RequestParam(required = false) @Min(1) Integer pageNo,
            @RequestParam(required = false) @Min(1) @Max(100) Integer pageSize) {
        final var pagination = PageQuery.withFallback(pageNo, pageSize, query.page(), query.size());
        final var criteria = new ConfigPageQuery(query.appCode(), query.group(), query.keyword(),
                pagination.getPageNo(), pagination.getPageSize(), query.categoryId());
        return page(criteria);
    }

    /** 按完整的系统参数查询条件读取一页。 */
    public RestResponse<ConfigPageVO> page(ConfigPageQuery query) {
        return service.page(query).fold(RestResponse::fail, RestResponse::success);
    }
}
