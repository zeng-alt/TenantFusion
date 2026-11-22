package com.github.zeng.alt.config.server.entity;

import com.github.zeng.alt.domain.base.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/**
 * 平台配置分类，不参与租户隔离。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Entity
@Table(name = "sys_config_category")
@Getter
@Setter
public class ConfigCategoryEntity extends BaseEntity<Long> {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "category_id")
    private Long categoryId;
    @Column(name = "app_id", nullable = false)
    private Long appId;
    @Column(name = "parent_id")
    private Long parentId;
    @Column(name = "name", nullable = false, length = 128)
    private String name;
    @Column(name = "group_name", nullable = false, length = 128)
    private String groupName;
    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder;

    @Override
    public Long getId() { return categoryId; }
}
