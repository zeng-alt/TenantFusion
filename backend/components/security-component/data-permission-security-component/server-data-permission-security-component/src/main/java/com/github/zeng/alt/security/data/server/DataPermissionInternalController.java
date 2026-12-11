package com.github.zeng.alt.security.data.server;

import com.github.zeng.alt.feign.api.ServiceCallMode;
import com.github.zeng.alt.feign.security.ServiceCallAuthentication;
import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.security.data.remote.dto.DataPermissionDefinitionsCmd;
import com.github.zeng.alt.security.data.remote.dto.DataPermissionQueryDto;
import com.github.zeng.alt.security.data.remote.DataPermissionRemoteApi;
import com.github.zeng.alt.security.data.remote.dto.DataPermissionScopeDto;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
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
    public ResponseEntity<?> resolve(@Valid @ModelAttribute DataPermissionQueryDto query) {
        final var caller = caller(ServiceCallMode.USER);
        if (!query.tenant().equals(TenantContextHolder.getTenantId()) || !(caller.getPrincipal() instanceof SecurityUser)) {
            throw new AccessDeniedException("数据查询租户与用户票据不匹配");
        }
        return authority.resolve(caller.getClientId(), query).fold(
                message -> ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, message)),
                scope -> ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new DataPermissionScopeDto(query, scope)));
    }

    @PutMapping(DataPermissionRemoteApi.DEFINITIONS_PATH)
    public ResponseEntity<?> replace(@Valid @RequestBody DataPermissionDefinitionsCmd command) {
        final var caller = caller(ServiceCallMode.SERVICE);
        return definitions.replace(caller.getClientId(), command.definitions()).fold(
                message -> ResponseEntity.badRequest()
                        .body(ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, message)),
                ResponseEntity::ok);
    }

    private ServiceCallAuthentication caller(ServiceCallMode mode) {
        if (UserContextHolder.getAuthentication() instanceof ServiceCallAuthentication authentication
                && authentication.isAuthenticated() && authentication.getMode() == mode) {
            return authentication;
        }
        throw new AccessDeniedException("需要匹配的内部调用身份");
    }
}
