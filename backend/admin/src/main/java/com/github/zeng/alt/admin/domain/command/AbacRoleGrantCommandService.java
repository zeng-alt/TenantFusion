package com.github.zeng.alt.admin.domain.command;

import com.github.zeng.alt.admin.domain.event.AbacRoleGrantsChangedEvent;
import com.github.zeng.alt.admin.domain.model.AbacRole;
import com.github.zeng.alt.admin.domain.model.AbacRoleGrant;
import com.github.zeng.alt.admin.domain.port.AbacManagementAccess;
import com.github.zeng.alt.admin.domain.port.AbacRoleGrantRepository;
import io.vavr.control.Either;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 替换当前租户内某个 ABAC 方法的角色授权。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Service
@RequiredArgsConstructor
public class AbacRoleGrantCommandService {
    private final AbacManagementAccess access;
    private final AbacRoleGrantRepository grants;
    private final ApplicationEventPublisher events;

    @Transactional(rollbackFor = Exception.class)
    public Either<String, Set<String>> update(String operation, Set<String> roleCodes) {
        final String tenant = access.requireRoleGrantTenant();
        final Long permissionId = access.requireLocalPermissionId(operation);
        final List<AbacRole> desired = roleCodes.isEmpty() ? List.of() : grants.listEnabledRoles(tenant, roleCodes);
        if (desired.size() != roleCodes.size()) {
            return Either.left("请选择当前租户的有效角色");
        }
        final List<AbacRoleGrant> existing = grants.listGrants(tenant, permissionId);
        final Set<Long> existingRoleIds = existing.stream().map(AbacRoleGrant::roleId).collect(Collectors.toSet());
        final List<AbacRoleGrant> revoked = existing.stream()
                .filter(grant -> !roleCodes.contains(grant.roleCode())).toList();
        final List<AbacRole> added = desired.stream().filter(role -> !existingRoleIds.contains(role.id())).toList();
        revoked.forEach(grants::revoke);
        added.forEach(role -> grants.grant(tenant, permissionId, role));
        if (!revoked.isEmpty() || !added.isEmpty()) {
            events.publishEvent(new AbacRoleGrantsChangedEvent(tenant, operation, roleCodes));
        }
        return Either.right(Set.copyOf(roleCodes));
    }
}
