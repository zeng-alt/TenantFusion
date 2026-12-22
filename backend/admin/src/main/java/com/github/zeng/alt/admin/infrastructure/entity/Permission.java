package com.github.zeng.alt.admin.infrastructure.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.github.zeng.alt.api.exception.BaseException;
import com.github.zeng.alt.domain.key.SnowflakeId;
import com.github.zeng.alt.rest.annotation.QueryField;
import com.github.zeng.alt.rest.annotation.QueryType;
import com.github.zeng.alt.tenant.row.TenantBaseEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

@Entity()
@Table(name = "main_permission")
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "resource_type", discriminatorType = DiscriminatorType.STRING, length = 31)
@Getter @Setter
@SQLDelete(sql = """
    update main_permission
    set is_deleted=true
    where permission_id=?
""")
@SQLRestriction("is_deleted=false")
public abstract class Permission extends TenantBaseEntity<Long> {

    @Id
    @SnowflakeId
    private Long permissionId;

    @Column(length = 128)
    @QueryField(type = QueryType.LIKE)
    private String code;
    @QueryField(type = QueryType.LIKE)
    private String name;

    @Column(name = "resource_type", insertable = false, updatable = false)
    private String resourceType;

    @Column(length = 500)
    private String description;

    @Column(name = "is_enabled")
    private Boolean enabled;

    @Column(name = "is_deleted")
    private Boolean deleted;

    @Transient
    @JsonIgnore
    @Setter(AccessLevel.NONE)
    private transient String oldCode;

    @JsonIgnore
    @OneToMany(mappedBy = "permission", fetch = FetchType.LAZY, cascade = CascadeType.REMOVE, orphanRemoval = true)
    private Set<RolePermission> rolePermissions = new HashSet<>();

    @Override
    @JsonIgnore
    public @Nullable Long getId() {
        return permissionId;
    }

    @PostLoad
    void rememberCode() {
        oldCode = code;
    }

    @PreUpdate
    void validateCode() {
        if (!Objects.equals(code, oldCode)) {
            throw new BaseException("权限不能修改标识code字段");
        }
    }

    @PrePersist
    public void prePersist() {
        if (code == null) {
            throw new BaseException("权限标识code不能为空");
        }
        rememberCode();
        enabled = Objects.requireNonNullElse(enabled, true);
        deleted = Objects.requireNonNullElse(deleted, false);
    }
}
