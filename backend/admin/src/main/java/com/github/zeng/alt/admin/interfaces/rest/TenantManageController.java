package com.github.zeng.alt.admin.interfaces.rest;

import com.github.zeng.alt.admin.query.api.TenantManageService;
import com.github.zeng.alt.admin.domain.command.TenantCreateCmd;
import com.github.zeng.alt.admin.domain.command.TenantUpdateCmd;
import com.github.zeng.alt.admin.domain.model.TenantVO;
import com.github.zeng.alt.admin.domain.model.TenantPageQuery;
import com.github.zeng.alt.api.rest.PageRestResponse;
import com.github.zeng.alt.api.rest.RestResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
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
    public PageRestResponse<TenantVO> page(
            @RequestParam(defaultValue = "") @Size(max = 255) String keyword,
            @RequestParam(required = false) Boolean enabled,
            @RequestParam(required = false) @Size(max = 64) String sourceId,
            @RequestParam(defaultValue = "1") @Min(1) int pageNo,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int pageSize
    ) {
        final var tenants = service.page(new TenantPageQuery(keyword, enabled, sourceId, pageNo, pageSize));
        return PageRestResponse.of(tenants.getContent(), tenants.getTotalElements(), pageSize, pageNo);
    }

    @PostMapping
    public RestResponse<?> create(@Valid @RequestBody TenantCreateCmd command) {
        return service.create(command).fold(RestResponse::fail, RestResponse::success);
    }

    @PatchMapping("/{tenantId}")
    public RestResponse<?> update(@PathVariable String tenantId, @Valid @RequestBody TenantUpdateCmd command) {
        return service.update(tenantId, command).fold(RestResponse::fail, RestResponse::success);
    }

    @DeleteMapping("/{tenantId}")
    public RestResponse<?> delete(@PathVariable String tenantId) {
        return service.delete(tenantId).fold(RestResponse::fail, RestResponse::success);
    }
}
