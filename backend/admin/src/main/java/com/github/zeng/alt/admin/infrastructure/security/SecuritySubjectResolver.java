package com.github.zeng.alt.admin.infrastructure.security;

import com.github.zeng.alt.admin.domain.port.security.AbacUserDto;
import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.security.core.properties.SecurityProperties;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import io.vavr.control.Either;
import io.vavr.control.Option;
import io.vavr.control.Try;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.NamedInterface;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Objects;

/**
 * 在登录租户和当前数据租户之间解析已认证用户、身份快照及可用角色。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Service
@NamedInterface("security")
@RequiredArgsConstructor
public class SecuritySubjectResolver {
    private final SecurityProperties properties;

    /** 校验登录用户与当前租户，不加载 RBAC 权限或执行 ABAC 策略。 */
    public Either<String, SecurityUser> getAuthenticatedUser(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof SecurityUser user) || !user.isEnabled()) {
            return Either.left("当前用户未登录或已禁用");
        }
        if (!StringUtils.hasText(user.getTenant()) || !StringUtils.hasText(TenantContextHolder.getTenantId())
                || (!user.getTenant().equals(TenantContextHolder.getTenantId())
                        && (!canSwitchTenant(user) || !TenantContextHolder.getTenantId().equals(user.getActiveTenant())))) {
            return Either.left("认证租户与当前数据租户不一致");
        }
        return Either.right(user);
    }

    /** 从已认证的身份快照读取数据权限所需的主体属性。 */
    public Either<String, AbacUserDto> resolvePrincipal() {
        return getAuthenticatedUser(UserContextHolder.getAuthentication()).flatMap(this::subject);
    }

    /** 读取登录身份的角色选择。切换租户时，原租户的角色不参与目标租户授权。 */
    List<String> selectedRoles(SecurityUser user) {
        if (!user.getTenant().equals(TenantContextHolder.getTenantId())) {
            return List.of();
        }
        return user.selectedRoleCodes();
    }

    boolean hasAdmin(SecurityUser user) {
        final SecurityProperties.AdminRole admin = properties.getAdmin();
        return Boolean.TRUE.equals(admin.getEnabled()) && (Objects.equals(admin.getId(), user.getId())
                || Option.of(user.getCurrentRole()).map(GrantedAuthority::getAuthority)
                        .filter(admin.getCode()::equalsIgnoreCase).isDefined());
    }

    Either<String, AbacUserDto> subject(SecurityUser user) {
        if (!user.isIdentitySnapshotLoaded()) {
            return Either.left("当前认证上下文缺少用户属性");
        }
        return Try.of(() -> Long.parseLong(user.getId())).toEither()
                .mapLeft(ignored -> "用户标识无效")
                .map(id -> new AbacUserDto(id, user.getTenant(), Option.of(user.getIdentityDepartmentId()), user.isEnabled()));
    }

    private boolean canSwitchTenant(SecurityUser user) {
        final var admin = properties.getAdmin();
        return Boolean.TRUE.equals(admin.getEnabled()) && StringUtils.hasText(admin.getId())
                && StringUtils.hasText(admin.getTenant()) && Objects.equals(admin.getId(), user.getId())
                && Objects.equals(admin.getTenant(), user.getTenant());
    }

}
