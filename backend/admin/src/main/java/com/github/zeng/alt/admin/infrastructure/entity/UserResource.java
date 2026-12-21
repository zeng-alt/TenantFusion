package com.github.zeng.alt.admin.infrastructure.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.github.zeng.alt.tenant.row.TenantBaseEntity;
import com.github.zeng.alt.domain.key.SnowflakeId;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

@Entity
@Table(name = "main_user_resource")
@Getter @Setter
@SQLDelete(sql = """
    update main_user_resource
    set is_deleted=true
    where user_resource_id=?
""")
@SQLRestriction("is_deleted=false")
public class UserResource extends TenantBaseEntity<Long> {

    @Id @SnowflakeId
    private Long userResourceId;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resource_id")
    private Permission resource;    // 指向 main_permission.id

    @Column(name = "is_deleted")
    private Boolean deleted;

    @PrePersist
    void initializeDefaults() {
        deleted = Objects.requireNonNullElse(deleted, false);
    }

    @Override
    @JsonIgnore
    public @Nullable Long getId() {
        return userResourceId;
    }
}