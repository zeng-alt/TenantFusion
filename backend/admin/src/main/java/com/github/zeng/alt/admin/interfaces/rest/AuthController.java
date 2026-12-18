package com.github.zeng.alt.admin.interfaces.rest;

import com.github.zeng.alt.admin.domain.command.handler.UserCommandHandler;
import com.github.zeng.alt.admin.query.api.dto.PasswordDto;
import com.github.zeng.alt.api.rest.RestResponse;
import com.github.zeng.alt.captcha.core.CaptchaTemplate;
import com.github.zeng.alt.log.BusinessType;
import com.github.zeng.alt.log.Log;
import com.github.zeng.alt.security.api.LoginHelper;
import com.github.zeng.alt.security.api.LoginResponse;
import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.security.captcha.CaptchaAuthProperties;
import com.github.zeng.alt.security.core.properties.SecurityProperties;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.Map;
import java.util.Objects;

@Tag(name = "认证接口")
@RestController
@RequestMapping("/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final CaptchaTemplate captchaTemplate;
    private final CaptchaAuthProperties captchaAuthProperties;
    private final SecurityProperties securityProperties;
    private final LoginHelper loginHelper;
    private final UserCommandHandler userCommands;
    private final UserDetailsService users;

    @GetMapping("/captcha")
    @Operation(summary = "获取验证码")
    public void captcha(HttpServletResponse response) throws IOException {
        captchaTemplate.generate()
                .cookie(response, captchaAuthProperties.getCookieName())
                .writeTo(response);
    }


    @Operation(summary = "切换角色")
    @PostMapping("/current-role/switch/{code}/{rememberMe}")
    @Log(title = "切换当前角色", businessType = BusinessType.UPDATE, isSaveResponseData = false)
    public RestResponse<Map<String, Object>> switchRole(@PathVariable String code, @PathVariable boolean rememberMe, HttpServletRequest request, HttpServletResponse response) {
        final var current = UserContextHolder.getSecurityUser();
        if (current == null || !Objects.equals(current.getTenant(), TenantContextHolder.getTenantId())
                || !(users.loadUserByUsername(current.getUsername()) instanceof SecurityUser securityUser)
                || !securityUser.isEnabled() || !Objects.equals(current.getId(), securityUser.getId())
                || !Objects.equals(current.getTenant(), securityUser.getTenant())) {
            RestResponse<Map<String, Object>> status = RestResponse.status(401);
            return status.message("请重新登录");
        }
        final var selected = securityUser.getRoles().stream()
                .filter(role -> code.equalsIgnoreCase(role.getAuthority())).findFirst();
        if (selected.isEmpty()) {
            RestResponse<Map<String, Object>> fail = RestResponse.fail();
            return fail.message("当前用户没有["+code+"]角色");
        }
        securityUser.eraseCredentials();
        securityUser.setCurrentRole(selected.get());
        final LoginResponse reset = loginHelper.reset(securityUser, rememberMe, request, response);
        loginHelper.logout(request);
        return RestResponse.success(reset.getAttributes());
    }

    @Operation(summary = "获取默认内置的用户和角色")
    @GetMapping("/admin")
    public RestResponse<SecurityProperties.AdminRole> admin() {
        return RestResponse.success(securityProperties.getAdmin());
    }


    @Operation(summary = "修改自己的密码")
    @PostMapping("/password")
    @Log(title = "修改个人密码", businessType = BusinessType.UPDATE, isSaveRequestData = false)
    public RestResponse<Void> password(@Valid @RequestBody PasswordDto dto) {
        userCommands.changePassword(dto.getOldPassword(), dto.getNewPassword());
        return RestResponse.success();
    }

    @GetMapping("/logoff/{id}")
    @Log(title = "强制用户下线", businessType = BusinessType.FORCE)
    public RestResponse<Void> logoff(@PathVariable Long id) {
        loginHelper.logout(id);
        return RestResponse.success();
    }
}
