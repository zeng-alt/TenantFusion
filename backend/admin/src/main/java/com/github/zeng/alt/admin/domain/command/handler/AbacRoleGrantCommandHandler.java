package com.github.zeng.alt.admin.domain.command.handler;

import com.github.zeng.alt.admin.domain.event.AbacRoleGrantsChangedEvent;
import com.github.zeng.alt.admin.domain.model.value.AbacRole;
import com.github.zeng.alt.admin.domain.model.value.AbacRoleGrantChanges;
import com.github.zeng.alt.admin.domain.port.security.AbacManagementAccess;
import com.github.zeng.alt.admin.domain.port.repository.AbacRoleGrantRepository;
import io.vavr.control.Either;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

/**
 * 替换当前租户内某个 ABAC 方法的角色授权。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Service
@RequiredArgsConstructor
public class AbacRoleGrantCommandHandler {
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
        final var changes = AbacRoleGrantChanges.between(grants.listGrants(tenant, permissionId), desired);
        changes.revoked().forEach(grants::revoke);
        changes.added().forEach(role -> grants.grant(tenant, permissionId, role));
        if (changes.hasChanges()) {
            events.publishEvent(new AbacRoleGrantsChangedEvent(tenant, operation, roleCodes));
        }
        return Either.right(Set.copyOf(roleCodes));
    }
}
