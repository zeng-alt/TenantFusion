package com.github.zeng.alt.admin.infrastructure.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.github.zeng.alt.admin.infrastructure.listener.RolePermissionListener;
import com.github.zeng.alt.tenant.row.TenantBaseEntity;
import com.github.zeng.alt.domain.key.SnowflakeId;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;

@Entity
@Table(name = "main_role_permission")
@EntityListeners(RolePermissionListener.class)
@Getter
@NoArgsConstructor
public class RolePermission extends TenantBaseEntity<Long> {

    @Id @SnowflakeId
    private Long rolePermissionId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "role_id")
    private Role role;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "permission_id")
    private Permission permission;

    public RolePermission(String tenant, Role role, Permission permission) {
        setTenantBy(tenant);
        this.role = role;
        this.permission = permission;
    }

    @Override
    @JsonIgnore
    public @Nullable Long getId() {
        return rolePermissionId;
    }
}
