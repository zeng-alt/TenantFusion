package com.github.zeng.alt.admin.interfaces.rest;

import com.github.zeng.alt.admin.query.api.RoleService;
import com.github.zeng.alt.admin.query.api.dto.AuthorizePermissionDto;
import com.github.zeng.alt.admin.query.api.dto.CreateRoleDto;
import com.github.zeng.alt.admin.query.api.dto.PatchRoleDto;
import com.github.zeng.alt.api.rest.RestResponse;
import com.github.zeng.alt.log.BusinessType;
import com.github.zeng.alt.log.Log;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Tag(name = "角色用户接口")
@RestController
@RequestMapping("/v1/role")
@RequiredArgsConstructor
public class RoleController {

    private final RoleService roleService;

    @Operation(summary = "新增角色")
    @PostMapping
    @Log(title = "新增角色", businessType = BusinessType.INSERT)
    public RestResponse<Void> create(@Valid @RequestBody CreateRoleDto dto) {
        roleService.create(dto);
        return RestResponse.success();
    }

    @Operation(summary = "修改角色")
    @PatchMapping("/{id}")
    @Log(title = "修改角色", businessType = BusinessType.UPDATE)
    public RestResponse<?> patchRole(@PathVariable Long id, @Valid @RequestBody PatchRoleDto dto) {
        return roleService.patchRole(id, dto).fold(RestResponse::fail, RestResponse::success);
    }

    @Operation(summary = "批量分配权限给角色")
    @PostMapping("/authorizePermission")
    @Log(title = "分配角色权限", businessType = BusinessType.GRANT)
    public RestResponse<Void> authorizePermission(@Valid @RequestBody AuthorizePermissionDto dto) {
        roleService.authorizePermission(dto);
        return RestResponse.success();
    }

    @Operation(summary = "给角色添加用户")
    @PatchMapping("/users/add/{roleId}")
    @Log(title = "添加角色成员", businessType = BusinessType.GRANT)
    public RestResponse<Void> addRoleUsers(@PathVariable Long roleId, @RequestBody Map<String, List<Long>> body) {
        List<Long> userIds = body.get("userIds");
        if (userIds == null || userIds.isEmpty()) {
            return RestResponse.fail("userIds不能为空");
        }
        roleService.addRoleUsers(roleId, userIds);
        return RestResponse.success();
    }

    @Operation(summary = "从角色移除用户")
    @PatchMapping("/users/remove/{roleId}")
    @Log(title = "移除角色成员", businessType = BusinessType.GRANT)
    public RestResponse<Void> removeRoleUsers(@PathVariable Long roleId, @RequestBody Map<String, List<Long>> body) {
        List<Long> userIds = body.get("userIds");
        if (userIds == null || userIds.isEmpty()) {
            return RestResponse.fail("userIds不能为空");
        }

        roleService.removeRoleUsers(roleId, userIds);
        return RestResponse.success();
    }
}
