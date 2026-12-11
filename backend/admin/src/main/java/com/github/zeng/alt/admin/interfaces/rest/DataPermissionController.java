package com.github.zeng.alt.admin.interfaces.rest;

import com.github.zeng.alt.admin.domain.model.SecurityOperationVO;
import com.github.zeng.alt.admin.domain.model.DataPermissionCatalogQuery;
import com.github.zeng.alt.admin.domain.model.DataPermissionCatalogVO;
import com.github.zeng.alt.admin.domain.model.DataPermissionPageQuery;
import com.github.zeng.alt.admin.domain.model.DataPermissionRoleOptionsVO;
import com.github.zeng.alt.admin.query.api.dto.DataPermissionRuleCmd;
import com.github.zeng.alt.admin.query.api.dto.DataPermissionRuleVO;
import com.github.zeng.alt.admin.query.api.DataPermissionService;
import com.github.zeng.alt.api.rest.PageEntity;
import com.github.zeng.alt.api.rest.PageRestResponse;
import com.github.zeng.alt.api.rest.RestResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;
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
@RegisterReflectionForBinding({DataPermissionPageQuery.class, DataPermissionRuleCmd.class, DataPermissionRuleVO.class,
        DataPermissionCatalogQuery.class, DataPermissionCatalogVO.class, SecurityOperationVO.class,
        DataPermissionRoleOptionsVO.class, DataPermissionRoleOptionsVO.RoleVO.class,
        PageEntity.class, PageRestResponse.class})
public class DataPermissionController {
    private final DataPermissionService service;

    @GetMapping("/permissions")
    public RestResponse<List<SecurityOperationVO>> listPermissions() {
        return RestResponse.success(service.listPermissions());
    }

    @GetMapping("/permissions/services")
    public RestResponse<List<String>> listPermissionServices() {
        return RestResponse.success(service.listPermissionServices());
    }

    @PostMapping("/permissions/search")
    public PageRestResponse<DataPermissionCatalogVO> pagePermissions(@Valid @RequestBody DataPermissionCatalogQuery query) {
        final var page = service.pagePermissions(query);
        return PageRestResponse.of(page.getContent(), page.getTotalElements(), page.getSize(), page.getNumber() + 1);
    }

    @GetMapping("/roles")
    public RestResponse<DataPermissionRoleOptionsVO> roleOptions() {
        return RestResponse.success(service.roleOptions());
    }

    @PostMapping("/search")
    public PageRestResponse<DataPermissionRuleVO> page(@Valid @RequestBody DataPermissionPageQuery query) {
        final var page = service.page(query);
        return PageRestResponse.of(page.getContent(), page.getTotalElements(), page.getSize(), page.getNumber() + 1);
    }

    @PostMapping
    public RestResponse<DataPermissionRuleVO> create(@Valid @RequestBody DataPermissionRuleCmd command) {
        return service.create(command).fold(RestResponse::fail, RestResponse::success);
    }

    @PutMapping("/{id}")
    public RestResponse<DataPermissionRuleVO> update(@PathVariable Long id, @Valid @RequestBody DataPermissionRuleCmd command) {
        return service.update(id, command).fold(RestResponse::fail, RestResponse::success);
    }

    @DeleteMapping("/{id}")
    public RestResponse<Boolean> delete(@PathVariable Long id) {
        return service.delete(id).fold(RestResponse::fail, RestResponse::success);
    }
}
