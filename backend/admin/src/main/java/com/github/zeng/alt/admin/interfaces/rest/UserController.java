package com.github.zeng.alt.admin.interfaces.rest;

import com.github.zeng.alt.admin.domain.command.handler.UserCommandHandler;
import com.github.zeng.alt.admin.domain.port.query.UserInfoDto;
import com.github.zeng.alt.admin.interfaces.mapper.UserCommandMapper;
import com.github.zeng.alt.admin.query.api.UserService;
import com.github.zeng.alt.admin.query.api.dto.*;
import com.github.zeng.alt.api.rest.RestResponse;
import com.github.zeng.alt.log.BusinessType;
import com.github.zeng.alt.log.Log;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * @author zengJiaJun
 * @since 2026年07月14日
 * @version 1.0
 */
@Tag(name = "用户接口")
@RestController
@RequestMapping("/v1/user")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final UserCommandHandler commands;
    private final UserCommandMapper mapper;

    @Operation(summary = "获取当前登录用户信息")
    @GetMapping("/detail")
    public RestResponse<CurrentUserDto> currentUser() {
        return RestResponse.success(userService.currentUser());
    }

    @Operation(summary = "获取用户基础信息（按userId或username）")
    @GetMapping("/info")
    public RestResponse<UserInfoDto> userInfo(@RequestParam(required = false) Long userId,
                                              @RequestParam(required = false) String username) {
        return RestResponse.success(userService.userInfo(userId, username));
    }

    @Operation(summary = "新增后台用户")
    @PostMapping
    @Log(title = "新增用户", businessType = BusinessType.INSERT, excludeParamNames = "password")
    public RestResponse<Void> create(@Valid @RequestBody CreateUserDto dto) {
        commands.create(mapper.toCommand(dto));
        return RestResponse.success();
    }

    @Operation(summary = "修改后台用户")
    @PatchMapping("/{id}")
    @Log(title = "修改用户", businessType = BusinessType.UPDATE)
    public RestResponse<?> patchUser(@PathVariable Long id, @Valid @RequestBody PatchUserDto dto) {
        return commands.patchUser(id, mapper.toCommand(dto)).fold(RestResponse::fail, RestResponse::success);
    }

    @Operation(summary = "修改用户密码")
    @PatchMapping("/password/reset/{id}")
    @Log(title = "重置用户密码", businessType = BusinessType.UPDATE, isSaveRequestData = false)
    public RestResponse<?> resetPassword(@PathVariable Long id, @Valid @RequestBody ResetUserPasswordDto dto) {
        return commands.resetPassword(id, dto.getPassword()).fold(RestResponse::fail, RestResponse::success);
    }

    @Operation(summary = "上传当前用户头像")
    @PostMapping(path = "/profile/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public RestResponse<?> updateAvatar(@RequestParam("file") MultipartFile file) {
        return userService.updateAvatar(file).fold(RestResponse::fail, RestResponse::success);
    }

    @Operation(summary = "修改自己的用户信息")
    @PatchMapping("/profile/{id}")
    @Log(title = "修改个人资料", businessType = BusinessType.UPDATE)
    public RestResponse<?> patchProfile(@PathVariable Long id, @Valid @RequestBody PatchProfileDto dto) {
        return commands.patchProfile(id, mapper.toProfile(dto)).fold(RestResponse::fail, RestResponse::success);
    }
}
