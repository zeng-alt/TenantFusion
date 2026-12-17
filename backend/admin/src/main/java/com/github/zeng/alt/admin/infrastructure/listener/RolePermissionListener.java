package com.github.zeng.alt.admin.infrastructure.listener;

import com.github.zeng.alt.admin.infrastructure.entity.AbacPermissionResource;
import com.github.zeng.alt.admin.infrastructure.entity.DataPermissionResource;
import com.github.zeng.alt.admin.infrastructure.entity.RolePermission;
import com.github.zeng.alt.security.abac.client.cache.AbacAuthorizationCache;
import com.github.zeng.alt.security.data.cache.DataPermissionCache;
import jakarta.persistence.PostPersist;
import jakarta.persistence.PostRemove;
import jakarta.persistence.PostUpdate;
import lombok.RequiredArgsConstructor;
import org.hibernate.Hibernate;
import org.springframework.stereotype.Component;

/**
 * 在业务权限的角色授权关系写入或撤销后安排缓存失效。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Component
@RequiredArgsConstructor
public class RolePermissionListener {
    private final DataPermissionCache dataCache;
    private final AbacAuthorizationCache abacCache;

    /** 根据授权涉及的权限类型清理对应角色的缓存。 */
    @PostPersist
    @PostUpdate
    @PostRemove
    public void invalidateRolePermissions(RolePermission grant) {
        final Object permissionEntity = Hibernate.unproxy(grant.getPermission());
        if (permissionEntity instanceof DataPermissionResource permission) {
            dataCache.invalidateRule(grant.getTenantBy(), permission.getServiceId(), permission.getResourceCode(),
                    grant.getRole().getCode());
        }
        if (permissionEntity instanceof AbacPermissionResource) {
            abacCache.invalidateRole(grant.getTenantBy(), grant.getRole().getCode());
        }
    }
}
