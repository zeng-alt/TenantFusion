package com.github.zeng.alt.admin.infrastructure.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.github.zeng.alt.admin.infrastructure.listener.UserListener;
import com.github.zeng.alt.admin.domain.port.security.UserDataPermission;
import com.github.zeng.alt.security.data.annotation.DataColumn;
import com.github.zeng.alt.security.data.column.DataColumnType;
import com.github.zeng.alt.security.data.annotation.DataResource;
import com.github.zeng.alt.security.data.jpa.fill.DataColumnInsertListener;
import com.github.zeng.alt.tenant.row.TenantBaseEntity;
import com.github.zeng.alt.domain.key.SnowflakeId;
import com.github.zeng.alt.domain.validation.UniqueCheck;
import com.github.zeng.alt.rest.annotation.QueryField;
import com.github.zeng.alt.rest.annotation.QueryType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.jspecify.annotations.Nullable;

import java.util.LinkedList;
import java.util.List;
import java.util.Objects;

@Entity
@Table(name = "main_user")
@DataResource(value = UserDataPermission.RESOURCE, name = "用户", requireScope = false)
@Getter
@Setter
@SQLDelete(sql = """
    update main_user
    set is_deleted=true
    where user_id=?
""")
@SQLRestriction("is_deleted=false")
@EntityListeners({UserListener.class, DataColumnInsertListener.class})
@UniqueCheck(field = "username")
public class User extends TenantBaseEntity<Long> {

    @Id @SnowflakeId
    @DataColumn(DataColumnType.OWNER)
    private Long userId;

    @Column(length = 64)
    @QueryField(type = QueryType.LIKE)
    private String username;
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String password;
    private String nickName;
    private String avatar;
    private String email;
    private String phoneNumber;
    @QueryField
    private String gender;

    @QueryField
    @DataColumn(value = DataColumnType.DEPARTMENT, fillOnInsert = true)
    private Long deptId;

    @QueryField
    @Column(name = "is_enabled")
    private Boolean enabled;

    @Column(name = "is_deleted")
    private Boolean deleted;

    @JsonIgnore
    @OneToMany(
            mappedBy = "user",
            fetch = FetchType.LAZY,
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    private List<UserRole> userRoles = new LinkedList<>();

    @JsonIgnore
    @OneToMany(mappedBy = "user", fetch = FetchType.LAZY)
    private List<UserResource> userResources = new LinkedList<>();

    @PrePersist
    void initializeDefaults() {
        enabled = Objects.requireNonNullElse(enabled, true);
        deleted = Objects.requireNonNullElse(deleted, false);
    }

    @Override
    @JsonIgnore
    public @Nullable Long getId() {
        return userId;
    }
}
