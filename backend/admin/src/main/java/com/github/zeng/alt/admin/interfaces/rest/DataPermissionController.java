package com.github.zeng.alt.admin.interfaces.rest;

import com.github.zeng.alt.admin.domain.command.DataPermissionRuleCmd;
import com.github.zeng.alt.admin.domain.command.handler.DataPermissionRuleCommandHandler;
import com.github.zeng.alt.admin.domain.port.query.SecurityOperationVO;
import com.github.zeng.alt.admin.domain.port.query.DataPermissionCatalogQuery;
import com.github.zeng.alt.admin.domain.port.query.DataPermissionCatalogVO;
import com.github.zeng.alt.admin.domain.port.query.DataPermissionPageQuery;
import com.github.zeng.alt.admin.domain.port.query.DataPermissionRoleOptionsVO;
import com.github.zeng.alt.admin.interfaces.mapper.DataPermissionRuleResponseMapper;
import com.github.zeng.alt.admin.query.api.dto.DataPermissionMatrixVO;
import com.github.zeng.alt.admin.query.api.dto.DataPermissionRuleVO;
import com.github.zeng.alt.admin.query.api.DataPermissionQueryService;
import com.github.zeng.alt.api.rest.PageRestResponse;
import com.github.zeng.alt.api.rest.RestResponse;
import com.github.zeng.alt.log.BusinessType;
import com.github.zeng.alt.log.Log;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 当前租户的数据权限工作台接口。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RestController
@RequestMapping("/v1/data-permissions")
@Tag(name = "数据权限管理")
@RequiredArgsConstructor
public class DataPermissionController {
    private final DataPermissionQueryService queries;
    private final DataPermissionRuleCommandHandler commands;
    private final DataPermissionRuleResponseMapper mapper;

    @GetMapping("/permissions")
    public RestResponse<List<SecurityOperationVO>> listPermissions() {
        return RestResponse.success(queries.listPermissions());
    }

    @GetMapping("/permissions/services")
    public RestResponse<List<String>> listPermissionServices() {
        return RestResponse.success(queries.listPermissionServices());
    }

    @PostMapping("/permissions/search")
    public PageRestResponse<DataPermissionCatalogVO> pagePermissions(@Valid @RequestBody DataPermissionCatalogQuery query) {
        return PageRestResponse.of(queries.pagePermissions(query));
    }

    @GetMapping("/roles")
    public RestResponse<DataPermissionRoleOptionsVO> roleOptions() {
        return RestResponse.success(queries.roleOptions());
    }

    @PostMapping("/matrix/search")
    public PageRestResponse<DataPermissionMatrixVO> pageMatrix(@Valid @RequestBody DataPermissionCatalogQuery query) {
        return PageRestResponse.of(queries.pageMatrix(query));
    }

    @PostMapping("/search")
    public PageRestResponse<DataPermissionRuleVO> page(@Valid @RequestBody DataPermissionPageQuery query) {
        return PageRestResponse.of(queries.page(query));
    }

    @PostMapping
    @Log(title = "新增数据权限规则", businessType = BusinessType.INSERT)
    public RestResponse<DataPermissionRuleVO> create(@Valid @RequestBody DataPermissionRuleCmd command) {
        return commands.create(command).map(mapper::toVO).fold(RestResponse::fail, RestResponse::success);
    }

    @PutMapping("/{id}")
    @Log(title = "修改数据权限规则", businessType = BusinessType.UPDATE)
    public RestResponse<DataPermissionRuleVO> update(@PathVariable Long id, @Valid @RequestBody DataPermissionRuleCmd command) {
        return commands.update(id, command).map(mapper::toVO).fold(RestResponse::fail, RestResponse::success);
    }

    @DeleteMapping("/{id}")
    @Log(title = "删除数据权限规则", businessType = BusinessType.DELETE)
    public RestResponse<Boolean> delete(@PathVariable Long id) {
        return commands.delete(id).fold(RestResponse::fail, RestResponse::success);
    }
}
