package com.github.zeng.alt.admin.interfaces.rest;

import com.github.zeng.alt.admin.infrastructure.security.SecurityOperationVO;
import com.github.zeng.alt.admin.query.api.dto.DataPermissionPageQuery;
import com.github.zeng.alt.admin.query.api.dto.DataPermissionRuleCmd;
import com.github.zeng.alt.admin.query.api.dto.DataPermissionRuleVO;
import com.github.zeng.alt.admin.query.service.DataPermissionManagementService;
import com.github.zeng.alt.api.rest.PageEntity;
import com.github.zeng.alt.api.rest.PageRestResponse;
import com.github.zeng.alt.api.rest.RestResponse;
import com.github.zeng.alt.security.data.DataPermissionScope;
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
        SecurityOperationVO.class, DataPermissionScope.class, PageEntity.class, PageRestResponse.class})
public class DataPermissionController {
    private final DataPermissionManagementService service;

    @GetMapping("/permissions")
    public RestResponse<List<SecurityOperationVO>> listPermissions() {
        return RestResponse.success(service.listPermissions());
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
