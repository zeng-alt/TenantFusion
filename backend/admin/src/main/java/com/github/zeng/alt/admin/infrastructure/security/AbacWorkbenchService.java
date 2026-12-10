package com.github.zeng.alt.admin.infrastructure.security;

import com.github.zeng.alt.admin.query.api.dto.AbacPolicyCmd;
import com.github.zeng.alt.admin.query.api.dto.AbacSimulationCmd;
import com.github.zeng.alt.admin.query.api.dto.AbacSimulationVO;
import com.github.zeng.alt.security.abac.AbacFailure;
import com.github.zeng.alt.security.abac.AbacPolicy;
import com.github.zeng.alt.security.abac.client.cache.CachedAbacPolicyLoader;
import com.github.zeng.alt.security.abac.method.AbacSchemaDto;
import com.github.zeng.alt.security.abac.policy.AbacPolicyDto;
import com.github.zeng.alt.security.abac.policy.AbacPolicyQuery;
import com.github.zeng.alt.security.abac.server.AbacPolicyCreateCmd;
import com.github.zeng.alt.security.abac.server.AbacPolicyService;
import com.github.zeng.alt.security.api.AuthHelper;
import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import io.vavr.control.Either;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 管理入口的身份/租户边界及策略生命周期编排。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Service
@RequiredArgsConstructor
public class AbacWorkbenchService {
    private final AbacWorkbenchRepository repository;
    private final AbacWorkbenchTemplate template;
    private final AbacPolicyService policies;
    private final CachedAbacPolicyLoader cache;
    private final AuthHelper auth;
    private final SecurityOperationCatalog catalog;

    public List<SecurityOperationVO> listPermissions() {
        tenant("abac:permissions:read");
        return catalog.list(SecurityOperationKind.ABAC);
    }

    public List<AbacPolicyDto> listPolicies(String permission) {
        final String tenant = tenant("abac:policies:read");
        requirePermission(permission);
        return repository.listPolicies(tenant, permission);
    }

    public AbacSchemaDto schema(String permission) {
        tenant("abac:metadata:read");
        requirePermission(permission);
        return template.schema(permission);
    }

    public AbacSimulationVO simulate(AbacSimulationCmd command) {
        final String tenant = tenant("abac:simulate");
        requirePermission(command.permission());
        return template.simulate(tenant, command);
    }

    public Either<AbacFailure, AbacPolicyDto> create(AbacPolicyCmd command) {
        final String tenant = tenant("abac:policies:create");
        return template.validate(command).flatMap(ignored -> policies.create(new AbacPolicyCreateCmd(tenant,
                command.permission(),
                command.condition(),
                command.preAuth())))
                .map(AbacPolicyDto::from);
    }

    public Either<AbacFailure, AbacPolicyDto> update(String id, AbacPolicyCmd command) {
        final String tenant = tenant("abac:policies:update");
        return template.validate(command).flatMap(ignored -> policies.update(new AbacPolicy(id,
                tenant,
                command.permission(),
                command.condition(),
                command.preAuth())))
                .map(AbacPolicyDto::from);
    }

    public Either<AbacFailure, Boolean> delete(String id) {
        return policies.delete(tenant("abac:policies:delete"), id);
    }

    public Either<AbacFailure, Boolean> refresh(String permission) {
        final String tenant = tenant("abac:policies:refresh");
        requirePermission(permission);
        return cache.refresh(List.of(new AbacPolicyQuery(tenant, permission)));
    }

    private String tenant(String permission) {
        final String tenant = TenantContextHolder.getTenantId();
        final var user = UserContextHolder.getSecurityUser();
        if (tenant == null || user == null
                || (!tenant.equals(user.getTenant()) && !tenant.equals(user.getActiveTenant()))
                || !(auth.hasAdmin() || auth.hasAuthority(permission))) {
            throw new AccessDeniedException("无权管理当前租户的 ABAC 策略");
        }
        return tenant;
    }

    private void requirePermission(String permission) {
        if (catalog.find(SecurityOperationKind.ABAC, permission).isEmpty()) {
            throw new AccessDeniedException("未声明该 ABAC 方法权限");
        }
    }
}
