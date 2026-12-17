package com.github.zeng.alt.admin.domain.command.handler;

import com.github.zeng.alt.admin.domain.command.AbacPolicyCmd;
import com.github.zeng.alt.admin.domain.command.AbacPolicyOrderCmd;
import com.github.zeng.alt.admin.domain.port.security.AbacManagementAccess;
import com.github.zeng.alt.admin.domain.port.security.AbacPolicyMaintenance;
import com.github.zeng.alt.admin.domain.port.repository.AbacPolicyRuleRepository;
import com.github.zeng.alt.security.abac.AbacFailure;
import com.github.zeng.alt.security.abac.AbacPolicy;
import com.github.zeng.alt.security.abac.event.AbacPolicyChangedEvent;
import com.github.zeng.alt.security.abac.policy.AbacPolicyDto;
import com.github.zeng.alt.security.abac.policy.AbacPolicyQuery;
import com.github.zeng.alt.security.abac.server.AbacPolicyCreateCmd;
import com.github.zeng.alt.security.abac.server.AbacPolicyService;
import io.vavr.control.Either;
import io.vavr.control.Try;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Set;

/**
 * 编排当前租户的策略写入与缓存刷新。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Service
@RequiredArgsConstructor
public class AbacPolicyCommandHandler {
    private final AbacManagementAccess access;
    private final AbacPolicyMaintenance maintenance;
    private final AbacPolicyService policies;
    private final AbacPolicyRuleRepository rules;
    private final ApplicationEventPublisher events;

    public Either<AbacFailure, AbacPolicyDto> create(AbacPolicyCmd command, String serviceId) {
        final String tenant = access.requireTenant("abac:policies:create");
        access.requireLocalEditorService(serviceId);
        return maintenance.validate(command.permission(), command.condition(), command.preAuth())
                .flatMap(ignored -> policies.create(new AbacPolicyCreateCmd(tenant, command.permission(),
                        command.condition(), command.preAuth())))
                .map(AbacPolicyDto::from);
    }

    public Either<AbacFailure, AbacPolicyDto> update(String id, AbacPolicyCmd command, String serviceId) {
        final String tenant = access.requireTenant("abac:policies:update");
        access.requireLocalEditorService(serviceId);
        if (StringUtils.hasText(serviceId)) {
            final Long permissionId = access.requirePermissionId(serviceId, command.permission());
            if (!Try.of(() -> Long.valueOf(id)).toOption()
                    .exists(policyId -> maintenance.exists(tenant, permissionId, policyId))) {
                return Either.left(new AbacFailure("POLICY_NOT_FOUND", "当前权限下不存在该策略"));
            }
        }
        return maintenance.validate(command.permission(), command.condition(), command.preAuth())
                .flatMap(ignored -> policies.update(new AbacPolicy(id, tenant, command.permission(),
                        command.condition(), command.preAuth())))
                .map(AbacPolicyDto::from);
    }

    public Either<AbacFailure, Boolean> delete(String id) {
        return policies.delete(access.requireTenant("abac:policies:delete"), id);
    }

    @Transactional(rollbackFor = Exception.class)
    public Either<AbacFailure, Boolean> move(Long id, AbacPolicyOrderCmd command) {
        final String tenant = access.requireTenant("abac:policies:reorder");
        access.requireLocalEditorService(command.serviceId());
        final Long permissionId = access.requirePermissionId(command.serviceId(), command.permission());
        rules.lock(tenant, Set.of(permissionId));
        final var previous = rules.listOrder(tenant, permissionId, command.preAuth());
        return previous.move(id, command.position()).map(reordered -> {
            if (previous.equals(reordered)) {
                return false;
            }
            rules.savePositions(reordered.positions());
            events.publishEvent(new AbacPolicyChangedEvent(List.of(new AbacPolicyQuery(tenant, command.permission()))));
            return true;
        });
    }

    public Either<AbacFailure, Boolean> refresh(String permission) {
        final String tenant = access.requireTenant("abac:policies:refresh");
        access.requireLocalPermissionId(permission);
        return maintenance.refresh(tenant, permission);
    }
}
