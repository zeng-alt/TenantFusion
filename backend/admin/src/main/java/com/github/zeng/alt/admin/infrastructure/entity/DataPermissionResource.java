package com.github.zeng.alt.admin.infrastructure.entity;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

/**
 * 可配置数据范围的数据资源定义。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Entity
@DiscriminatorValue("DATA")
public class DataPermissionResource extends BusinessPermission {
}
