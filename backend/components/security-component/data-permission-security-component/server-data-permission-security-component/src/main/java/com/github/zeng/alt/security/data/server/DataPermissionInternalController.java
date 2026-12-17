package com.github.zeng.alt.security.data.server;

import com.github.zeng.alt.api.rest.RestResponse;
import com.github.zeng.alt.feign.api.ServiceCallMode;
import com.github.zeng.alt.feign.security.ServiceCallAuthentication;
import com.github.zeng.alt.log.BusinessType;
import com.github.zeng.alt.log.Log;
import com.github.zeng.alt.log.OperatorType;
import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.security.data.remote.dto.DataPermissionDefinitionsCmd;
import com.github.zeng.alt.security.data.remote.dto.DataPermissionQueryDto;
import com.github.zeng.alt.security.data.remote.DataPermissionRemoteApi;
import com.github.zeng.alt.security.data.remote.dto.DataPermissionScopeDto;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * 使用内部用户委托解析范围，服务身份仅用于登记自身查询定义。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RestController
public class DataPermissionInternalController {
    private final DataPermissionAuthority authority;
    private final DataPermissionDefinitionStore definitions;

    public DataPermissionInternalController(DataPermissionAuthority authority, DataPermissionDefinitionStore definitions) {
        this.authority = authority;
        this.definitions = definitions;
    }

    @GetMapping(DataPermissionRemoteApi.RESOLVE_PATH)
    public RestResponse<DataPermissionScopeDto> resolve(
            @Valid @ModelAttribute DataPermissionQueryDto query,
            HttpServletResponse response
    ) {
        final var caller = caller(ServiceCallMode.USER);
        if (!query.tenant().equals(TenantContextHolder.getTenantId()) || !(caller.getPrincipal() instanceof SecurityUser)) {
            throw new AccessDeniedException("数据查询租户与用户票据不匹配");
        }
        response.setHeader(HttpHeaders.CACHE_CONTROL, CacheControl.noStore().getHeaderValue());
        return authority.resolve(caller.getClientId(), query).fold(message -> {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            return RestResponse.<DataPermissionScopeDto>fail(message).code(HttpServletResponse.SC_FORBIDDEN);
        }, scope -> RestResponse.success(new DataPermissionScopeDto(query, scope)));
    }

    @PutMapping(DataPermissionRemoteApi.DEFINITIONS_PATH)
    @Log(title = "同步数据权限定义", businessType = BusinessType.UPDATE, operatorType = OperatorType.OTHER)
    public RestResponse<Boolean> replace(
            @Valid @RequestBody DataPermissionDefinitionsCmd command,
            HttpServletResponse response
    ) {
        final var caller = caller(ServiceCallMode.SERVICE);
        return definitions.replace(caller.getClientId(), command.definitions()).fold(message -> {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            return RestResponse.<Boolean>fail(message).code(HttpServletResponse.SC_BAD_REQUEST);
        }, RestResponse::success);
    }

    private ServiceCallAuthentication caller(ServiceCallMode mode) {
        if (UserContextHolder.getAuthentication() instanceof ServiceCallAuthentication authentication
                && authentication.isAuthenticated() && authentication.getMode() == mode) {
            return authentication;
        }
        throw new AccessDeniedException("需要匹配的内部调用身份");
    }
}
