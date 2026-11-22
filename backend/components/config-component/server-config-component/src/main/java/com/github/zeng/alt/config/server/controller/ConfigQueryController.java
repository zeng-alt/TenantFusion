package com.github.zeng.alt.config.server.controller;

import com.github.zeng.alt.api.rest.RestResponse;
import com.github.zeng.alt.config.server.model.ConfigPageQuery;
import com.github.zeng.alt.config.server.model.ConfigPageVO;
import com.github.zeng.alt.config.server.service.ConfigQueryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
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
    public RestResponse<ConfigPageVO> page(@Valid @ModelAttribute ConfigPageQuery query) {
        return service.page(query).fold(RestResponse::fail, RestResponse::success);
    }
}
