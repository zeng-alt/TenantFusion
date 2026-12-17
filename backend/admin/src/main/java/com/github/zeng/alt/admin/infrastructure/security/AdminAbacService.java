package com.github.zeng.alt.admin.infrastructure.security;

import com.github.zeng.alt.admin.domain.port.security.AbacUserDto;
import com.github.zeng.alt.admin.infrastructure.repository.RolePermissionRepository;
import com.github.zeng.alt.security.abac.client.cache.AbacAuthorizationCache;
import com.github.zeng.alt.security.abac.AbacMethodContext;
import com.github.zeng.alt.security.abac.method.AbacEnvironmentProvider;
import com.github.zeng.alt.security.abac.method.AbacSubject;
import com.github.zeng.alt.security.abac.method.AbacSubjectProvider;
import com.github.zeng.alt.security.abac.method.AbacValueResolver;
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
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 为方法级 ABAC 与数据权限解析可信主体，校验认证用户、租户和适用的方法权限。
 * 所有资源属性由业务层提供，不从请求体或请求头复制授权属性。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Service
@NamedInterface("security")
@RequiredArgsConstructor
public class AdminAbacService implements AbacSubjectProvider, AbacEnvironmentProvider {
    private final SecurityProperties properties;
    private final RolePermissionRepository rolePermissions;
    private final SecurityOperationCatalog catalog;
    private final AbacAuthorizationCache authorizationCache;
    private final AbacValueResolver values = new AbacValueResolver();

    /** 按业务权限和活跃角色解析方法授权的可信主体。 */
    @Override
    public Either<String, AbacSubject> resolve(String permission) {
        return getAuthenticatedUser(UserContextHolder.getAuthentication())
                .flatMap(user -> Try.of(() -> methodSubject(user, permission)).toEither()
                        .mapLeft(ignored -> "方法权限加载失败").flatMap(result -> result));
    }

    /** 从已认证的身份快照读取数据权限所需的主体属性。 */
    public Either<String, AbacUserDto> resolvePrincipal() {
        return getAuthenticatedUser(UserContextHolder.getAuthentication()).flatMap(this::subject);
    }

    private Either<String, AbacSubject> methodSubject(SecurityUser user, String permission) {
        final String tenant = TenantContextHolder.getTenantId();
        final boolean admin = hasAdmin(user);
        final var cached = authorizationCache.service(tenant, catalog.serviceId());
        if (!cached.enabled(permission, () -> catalog.isAbacEnabled(tenant, permission))) {
            return Either.left("未声明该 ABAC 方法权限");
        }
        final List<String> roles = selectedRoles(user);
        final Set<String> permissions = admin ? Set.of() : cached.operations(Set.copyOf(roles), missing ->
                rolePermissions.listMethodOperations(tenant, catalog.serviceId(), missing).stream()
                        .collect(Collectors.groupingBy(RolePermissionRepository.MethodOperation::getRoleCode,
                                Collectors.mapping(RolePermissionRepository.MethodOperation::getPermissionCode,
                                        Collectors.toSet()))));
        if (!admin && !permissions.contains(permission)) {
            return Either.left("没有方法执行权限");
        }
        final List<String> authorities =
                java.util.stream.Stream.concat(roles.stream(), permissions.stream()).distinct().toList();
        final Map<String, Object> authentication = Map.of("name", user.getUsername(), "authenticated", true,
                "roles", roles, "authorities", authorities);
        return subject(user)
                .map(dto -> new AbacSubject(tenant, principal(user, dto), authentication));
    }

    /** admin 当前策略不引用环境属性，贡献空环境；后续可在此补充全局环境快照。 */
    @Override
    public Map<String, Object> environment(AbacMethodContext context) {
        final var attributes = org.springframework.web.context.request.RequestContextHolder.getRequestAttributes();
        if (attributes instanceof org.springframework.web.context.request.ServletRequestAttributes servlet) {
            return Map.of("method", servlet.getRequest().getMethod(), "path", servlet.getRequest().getRequestURI(),
                    "hour", java.time.LocalDateTime.now().getHour());
        }
        return Map.of("method", "INTERNAL", "path", context.method().getName(),
                "hour", java.time.LocalDateTime.now().getHour());
    }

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

    private Map<String, Object> principal(SecurityUser user, AbacUserDto dto) {
        final Map<String, Object> attributes = values.projectResource(AbacUserDto.class, dto);
        attributes.put("username", user.getUsername());
        return attributes;
    }

    /** 读取登录身份的角色选择。切换租户时，原租户的角色不参与目标租户授权。 */
    List<String> selectedRoles(SecurityUser user) {
        if (!user.getTenant().equals(TenantContextHolder.getTenantId())) {
            return List.of();
        }
        final List<String> roles = user.getRoles().stream().map(GrantedAuthority::getAuthority).toList();
        return Option.of(user.getCurrentRole())
                .map(role -> roles.stream().filter(role.getAuthority()::equalsIgnoreCase).toList())
                .getOrElse(roles);
    }

    boolean hasAdmin(SecurityUser user) {
        final SecurityProperties.AdminRole admin = properties.getAdmin();
        return Boolean.TRUE.equals(admin.getEnabled()) && (Objects.equals(admin.getId(), user.getId())
                || Option.of(user.getCurrentRole()).map(GrantedAuthority::getAuthority)
                        .filter(admin.getCode()::equalsIgnoreCase).isDefined());
    }

    private Either<String, AbacUserDto> subject(SecurityUser user) {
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
