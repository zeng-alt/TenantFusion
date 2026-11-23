package com.github.zeng.alt.admin.infrastructure.config;

import com.github.zeng.alt.security.api.AuthHelper;
import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.security.core.properties.SecurityProperties;
import io.vavr.control.Option;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 业务配置与服务凭据的宿主平台权限边界，使用认证身份租户而非可切换的工作租户。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RequiredArgsConstructor
public class PlatformConfigInterceptor implements HandlerInterceptor {
    private final AuthHelper auth;
    private final SecurityProperties properties;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        final String platform = properties.getAdmin().getTenant();
        final boolean platformIdentity = Option.of(UserContextHolder.getSecurityUser())
                .filter(user -> StringUtils.hasText(platform) && platform.equals(user.getTenant())).isDefined();
        if (!platformIdentity || !auth.hasAdmin()) {
            throw new AccessDeniedException("仅允许平台管理员维护");
        }
        return true;
    }
}
