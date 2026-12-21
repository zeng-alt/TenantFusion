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
@Table(name = "main_policy_rule")
@Getter @Setter
@SQLDelete(sql = """
    update main_policy_rule
    set is_deleted=true
    where policy_rule_id=?
""")
@SQLRestriction("is_deleted=false")
public class PolicyRule extends TenantBaseEntity<Long> {

    @Id @SnowflakeId
    private Long policyRuleId;

    private String name;
    private String description;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "permission_id")
    private AbacPermissionResource permission;

    @Column(columnDefinition = "text")
    private String condition;

    @Column(name = "is_pre_auth")
    private Boolean preAuth;

    private Integer executionOrder;

    @Column(name = "is_deleted")
    private Boolean deleted;

    @PrePersist
    void initializeDefaults() {
        preAuth = Objects.requireNonNullElse(preAuth, true);
        deleted = Objects.requireNonNullElse(deleted, false);
    }

    @Override
    @JsonIgnore
    public @Nullable Long getId() {
        return policyRuleId;
    }
}
