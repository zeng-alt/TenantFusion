package com.github.zeng.alt.admin.infrastructure.tenantstore;

import com.github.zeng.alt.security.api.UserContextHolder;
import io.vavr.control.Option;
import org.springframework.modulith.NamedInterface;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

/**
 * 租户与数据源管理共用的 master 内置管理员权限边界。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Component
@NamedInterface("tenantstore")
public class PlatformTenantHelper {
    public void requireAdmin() {
        if (Option.of(UserContextHolder.getSecurityUser()).filter(user -> user.isEnabled()
                && "master".equals(user.getTenant()) && "1".equals(user.getId())).isEmpty()) {
            throw new AccessDeniedException("租户及数据源管理仅允许 master 租户的 1 号管理员操作");
        }
    }
}
