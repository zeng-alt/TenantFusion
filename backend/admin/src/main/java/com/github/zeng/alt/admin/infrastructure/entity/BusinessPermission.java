package com.github.zeng.alt.admin.infrastructure.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.PrePersist;
import lombok.Getter;
import lombok.Setter;

import java.util.Objects;

/**
 * 注解声明的业务权限，和菜单、HTTP 权限共用主表和角色关系。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Entity
@Getter
@Setter
public abstract class BusinessPermission extends Permission {
    private String serviceId;
    private String resourceCode;
    @Column(columnDefinition = "text")
    private String methodSignatures;
    private Boolean requiresPolicy;

    @PrePersist
    void initializeDefaults() {
        requiresPolicy = Objects.requireNonNullElse(requiresPolicy, false);
    }
}
