package com.github.zeng.alt.config.server.controller;

import com.github.zeng.alt.api.rest.RestResponse;
import com.github.zeng.alt.config.server.model.ConfigCategoryCmd;
import com.github.zeng.alt.config.server.service.ConfigCategoryService;
import com.github.zeng.alt.config.storage.model.ConfigCategoryDto;
import com.github.zeng.alt.log.BusinessType;
import com.github.zeng.alt.log.Log;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 平台参数分类树维护端点。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RestController
@RequestMapping("/api/config/admin/categories")
@RequiredArgsConstructor
public class ConfigCategoryController {
    private final ConfigCategoryService service;

    @GetMapping
    public RestResponse<List<ConfigCategoryDto>> list(@RequestParam String appCode) {
        return service.list(appCode).fold(RestResponse::fail, RestResponse::success);
    }

    @PostMapping
    @Log(title = "新增系统参数分类", businessType = BusinessType.INSERT)
    public RestResponse<ConfigCategoryDto> create(@Valid @RequestBody ConfigCategoryCmd command) {
        return service.create(command).fold(RestResponse::fail, RestResponse::success);
    }

    @PutMapping("/{id}")
    @Log(title = "修改系统参数分类", businessType = BusinessType.UPDATE)
    public RestResponse<ConfigCategoryDto> update(@PathVariable Long id, @Valid @RequestBody ConfigCategoryCmd command) {
        return service.update(id, command).fold(RestResponse::fail, RestResponse::success);
    }

    @DeleteMapping("/{id}")
    @Log(title = "删除系统参数分类", businessType = BusinessType.DELETE)
    public RestResponse<Long> delete(@PathVariable Long id) {
        return service.delete(id).fold(RestResponse::fail, RestResponse::success);
    }
}
