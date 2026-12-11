package com.github.zeng.alt.admin.domain.port;

import com.github.zeng.alt.admin.domain.model.AbacRole;
import com.github.zeng.alt.admin.domain.model.AbacRoleGrant;

import java.util.List;
import java.util.Set;

/**
 * 在显式租户边界内读取和维护 ABAC 角色授权关系。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public interface AbacRoleGrantRepository {
    List<AbacRoleGrant> listGrants(String tenant, Long permissionId);

    List<AbacRole> listEnabledRoles(String tenant, Set<String> roleCodes);

    void revoke(AbacRoleGrant grant);

    void grant(String tenant, Long permissionId, AbacRole role);
}
