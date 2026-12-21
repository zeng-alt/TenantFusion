package com.github.zeng.alt.admin.infrastructure.entity;

import com.github.zeng.alt.domain.key.SnowflakeId;
import com.github.zeng.alt.tenant.row.TenantBaseEntity;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

/**
 * 角色在特定资源下的数据范围配置。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Entity
@Table(name = "main_data_permission")
@Getter
@Setter
public class DataPermissionEntity extends TenantBaseEntity<Long> {
    @Id
    @SnowflakeId
    private Long dataPermissionId;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "permission_id")
    private DataPermissionResource permission;
    private String roleCode;
    @Column(name = "scope_type", length = 64, nullable = false)
    private String scope;
    @Column(name = "is_enabled", nullable = false)
    private Boolean enabled;
    @ElementCollection
    @CollectionTable(name = "main_data_permission_department", joinColumns = @JoinColumn(name = "data_permission_id"))
    @Column(name = "dept_id")
    private Set<Long> departmentIds = new HashSet<>();

    @PrePersist
    void initializeDefaults() {
        enabled = Objects.requireNonNullElse(enabled, true);
    }

    @Override
    public Long getId() {
        return dataPermissionId;
    }
}
