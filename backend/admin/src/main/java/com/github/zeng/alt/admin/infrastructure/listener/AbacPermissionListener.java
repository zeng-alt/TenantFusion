package com.github.zeng.alt.admin.infrastructure.listener;

import com.github.zeng.alt.admin.infrastructure.entity.AbacPermissionResource;
import com.github.zeng.alt.security.abac.client.cache.AbacAuthorizationCache;
import jakarta.persistence.PostPersist;
import jakarta.persistence.PostRemove;
import jakarta.persistence.PostUpdate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * ABAC 定义变更提交后清理定义及受影响的角色授权。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Component
@RequiredArgsConstructor
public class AbacPermissionListener {
    private final AbacAuthorizationCache cache;

    @PostPersist
    @PostUpdate
    @PostRemove
    public void invalidateAuthorization(AbacPermissionResource permission) {
        cache.invalidateService(permission.getTenantBy(), permission.getServiceId());
    }
}
