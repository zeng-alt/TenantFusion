package com.github.zeng.alt.admin.infrastructure.security;

import com.github.zeng.alt.admin.domain.port.security.AbacUserDto;
import com.github.zeng.alt.admin.infrastructure.repository.RolePermissionRepository;
import com.github.zeng.alt.security.abac.AbacMethodContext;
import com.github.zeng.alt.security.abac.client.cache.AbacAuthorizationCache;
import com.github.zeng.alt.security.abac.method.AbacEnvironmentProvider;
import com.github.zeng.alt.security.abac.method.AbacSubject;
import com.github.zeng.alt.security.abac.method.AbacSubjectProvider;
import com.github.zeng.alt.security.abac.method.AbacValueResolver;
import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import io.vavr.control.Either;
import io.vavr.control.Try;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.NamedInterface;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 为方法级 ABAC 装配可信主体，校验适用的方法权限。
 * 所有资源属性由业务层提供，不从请求体或请求头复制授权属性。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Service
@NamedInterface("security")
@RequiredArgsConstructor
public class AdminAbacService implements AbacSubjectProvider, AbacEnvironmentProvider {
    private final SecuritySubjectResolver subjects;
    private final RolePermissionRepository rolePermissions;
    private final SecurityOperationCatalog catalog;
    private final AbacAuthorizationCache authorizationCache;
    private final AbacValueResolver values = new AbacValueResolver();

    /** 按业务权限和活跃角色解析方法授权的可信主体。 */
    @Override
    public Either<String, AbacSubject> resolve(String permission) {
        return subjects.getAuthenticatedUser(UserContextHolder.getAuthentication())
                .flatMap(user -> Try.of(() -> methodSubject(user, permission)).toEither()
                        .mapLeft(ignored -> "方法权限加载失败").flatMap(result -> result));
    }

    private Either<String, AbacSubject> methodSubject(SecurityUser user, String permission) {
        final String tenant = TenantContextHolder.getTenantId();
        final boolean admin = subjects.hasAdmin(user);
        final var cached = authorizationCache.service(tenant, catalog.serviceId());
        if (!cached.enabled(permission, () -> catalog.isAbacEnabled(tenant, permission))) {
            return Either.left("未声明该 ABAC 方法权限");
        }
        final List<String> roles = subjects.selectedRoles(user);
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
        return subjects.subject(user)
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

    private Map<String, Object> principal(SecurityUser user, AbacUserDto dto) {
        final Map<String, Object> attributes = values.projectResource(AbacUserDto.class, dto);
        attributes.put("username", user.getUsername());
        return attributes;
    }

}
