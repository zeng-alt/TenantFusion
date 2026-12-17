package com.github.zeng.alt.admin.interfaces.rest;

import com.github.zeng.alt.admin.query.api.TenantManageService;
import com.github.zeng.alt.admin.domain.command.TenantCreateCmd;
import com.github.zeng.alt.admin.domain.command.TenantUpdateCmd;
import com.github.zeng.alt.admin.domain.port.query.TenantVO;
import com.github.zeng.alt.admin.domain.port.query.TenantPageQuery;
import com.github.zeng.alt.api.rest.PageRestResponse;
import com.github.zeng.alt.api.rest.RestResponse;
import com.github.zeng.alt.log.BusinessType;
import com.github.zeng.alt.log.Log;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 平台租户管理接口，与服务间只读元数据端点分开。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Tag(name = "租户管理")
@RestController
@RequestMapping("/v1/tenant")
@RequiredArgsConstructor
public class TenantManageController {
    private final TenantManageService service;

    @GetMapping
    public PageRestResponse<TenantVO> page(@Valid @ModelAttribute TenantPageQuery query) {
        return PageRestResponse.of(service.page(query));
    }

    @PostMapping
    @Log(title = "新增租户", businessType = BusinessType.INSERT)
    public RestResponse<?> create(@Valid @RequestBody TenantCreateCmd command) {
        return service.create(command).fold(RestResponse::fail, RestResponse::success);
    }

    @PatchMapping("/{tenantId}")
    @Log(title = "修改租户", businessType = BusinessType.UPDATE)
    public RestResponse<?> update(@PathVariable String tenantId, @Valid @RequestBody TenantUpdateCmd command) {
        return service.update(tenantId, command).fold(RestResponse::fail, RestResponse::success);
    }

    @DeleteMapping("/{tenantId}")
    @Log(title = "删除租户", businessType = BusinessType.DELETE)
    public RestResponse<?> delete(@PathVariable String tenantId) {
        return service.delete(tenantId).fold(RestResponse::fail, RestResponse::success);
    }
}
