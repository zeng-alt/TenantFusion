package com.github.zeng.alt.admin.infrastructure.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.github.zeng.alt.admin.infrastructure.listener.DictTypeListener;
import com.github.zeng.alt.domain.key.SnowflakeId;
import com.github.zeng.alt.domain.validation.UniqueCheck;
import com.github.zeng.alt.tenant.row.TenantBaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.util.Objects;

/**
 * @author zengJiaJun
 * @version 1.0
 * @crateTime 2025年05月16日 16:50
 */
@Entity
@Table(name="main_dict_type")
@Getter
@Setter
@EntityListeners(DictTypeListener.class)
@UniqueCheck(field = "dictCode")
public class DictType extends TenantBaseEntity<Long>{

    @Id
    @SnowflakeId
    private Long dictTypeId;

    private String dictName;

    private String dictCode;

    /**
     * 是否默认（Y是 N否）
     */
    private Boolean isDefault;

    private String remark;

    @Transient
    @JsonIgnore
    private transient Boolean oldIsDefault;


    @PrePersist
    void initializeDefaults() {
        isDefault = Objects.requireNonNullElse(isDefault, false);
    }

    @Override
    public Long getId(){
        return dictTypeId;
    }
}
