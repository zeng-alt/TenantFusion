package com.github.zeng.alt.admin.infrastructure.listener;

import com.github.zeng.alt.admin.infrastructure.entity.Role;
import com.github.zeng.alt.api.exception.BaseException;
import com.github.zeng.alt.security.abac.client.cache.AbacAuthorizationCache;
import com.github.zeng.alt.security.api.AuthHelper;
import com.github.zeng.alt.security.data.cache.DataPermissionCache;
import jakarta.persistence.PostRemove;
import jakarta.persistence.PostUpdate;
import jakarta.persistence.PreRemove;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * @author zengJiaJun
 * @since 2026年07月22日
 * @version 1.0
 */
@Component
@RequiredArgsConstructor
public class RoleListener {
    private final AuthHelper authHelper;
    private final DataPermissionCache dataCache;
    private final AbacAuthorizationCache abacCache;

    @PreRemove
    public void preRemove(Role role) {
        if (authHelper.hasAdminRole(role.getCode())) {
            throw new BaseException("超级管理员角色不能修改删除");
        }
    }

    /** 角色状态或存在性变化后清理该角色的数据规则及方法授权。 */
    @PostUpdate
    @PostRemove
    public void invalidateRolePermissions(Role role) {
        dataCache.invalidateRole(role.getTenantBy(), role.getCode());
        abacCache.invalidateRole(role.getTenantBy(), role.getCode());
    }
}
