package com.github.zeng.alt.admin.infrastructure.entity;

import com.github.zeng.alt.admin.infrastructure.listener.AbacPermissionListener;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;

/**
 * 可配置 ABAC 策略的方法权限定义。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Entity
@DiscriminatorValue("ABAC")
@EntityListeners(AbacPermissionListener.class)
public class AbacPermissionResource extends BusinessPermission {
}
