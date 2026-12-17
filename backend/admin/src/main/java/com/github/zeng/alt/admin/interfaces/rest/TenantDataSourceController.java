package com.github.zeng.alt.admin.interfaces.rest;

import com.github.zeng.alt.admin.query.api.TenantDataSourceService;
import com.github.zeng.alt.admin.domain.command.TenantDataSourceCmd;
import com.github.zeng.alt.admin.domain.port.query.TenantDataSourceVO;
import com.github.zeng.alt.api.rest.RestResponse;
import com.github.zeng.alt.log.BusinessType;
import com.github.zeng.alt.log.Log;
import jakarta.validation.Valid;
import java.util.List;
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
 * master 内置管理员的数据源管理接口。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/v1/tenant-datasource")
public class TenantDataSourceController {
    private final TenantDataSourceService service;

    @GetMapping
    public RestResponse<List<TenantDataSourceVO>> list() {
        return RestResponse.success(service.list());
    }

    @PostMapping
    @Log(
        title = "新增租户数据源",
        businessType = BusinessType.INSERT,
        excludeParamNames = {"jdbcUrl", "username", "password"}
    )
    public RestResponse<?> create(@Valid @RequestBody TenantDataSourceCmd command) {
        return service.create(command).fold(RestResponse::fail, RestResponse::success);
    }

    @PatchMapping("/{id}")
    @Log(
        title = "修改租户数据源",
        businessType = BusinessType.UPDATE,
        excludeParamNames = {"jdbcUrl", "username", "password"}
    )
    public RestResponse<?> update(@PathVariable String id, @Valid @RequestBody TenantDataSourceCmd command) {
        return service.update(id, command).fold(RestResponse::fail, RestResponse::success);
    }

    @DeleteMapping("/{id}")
    @Log(title = "删除租户数据源", businessType = BusinessType.DELETE)
    public RestResponse<?> delete(@PathVariable String id) {
        return service.delete(id).fold(RestResponse::fail, RestResponse::success);
    }

    @GetMapping("/{id}/databases")
    public RestResponse<?> listDatabases(@PathVariable String id) {
        return service.listDatabases(id).fold(RestResponse::fail, RestResponse::success);
    }

    @PostMapping("/test")
    public RestResponse<?> test(
            @RequestParam(required = false) String sourceId, @Valid @RequestBody TenantDataSourceCmd command
    ) {
        return service.test(sourceId, command).fold(RestResponse::fail, RestResponse::success);
    }
}
