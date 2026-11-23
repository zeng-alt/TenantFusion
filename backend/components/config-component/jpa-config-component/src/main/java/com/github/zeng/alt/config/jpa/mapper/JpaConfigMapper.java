package com.github.zeng.alt.config.jpa.mapper;

import com.github.zeng.alt.config.server.entity.ConfigAppEntity;
import com.github.zeng.alt.config.server.entity.ConfigCategoryEntity;
import com.github.zeng.alt.config.storage.model.ConfigCategoryDto;
import com.github.zeng.alt.config.server.entity.ConfigInfoEntity;
import com.github.zeng.alt.config.storage.model.ConfigAppDto;
import com.github.zeng.alt.config.storage.model.ConfigEntryDto;
import java.util.Optional;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;

/**
 * JPA 实体与中立存储模型的映射。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public abstract class JpaConfigMapper {
    @Mapping(target = "group", source = "groupName")
    public abstract ConfigCategoryDto toDto(ConfigCategoryEntity entity);

    @Mapping(target = "groupName", source = "group")
    public abstract ConfigCategoryEntity toEntity(ConfigCategoryDto category);

    public abstract ConfigAppDto toDto(ConfigAppEntity entity);

    public abstract ConfigAppEntity toEntity(ConfigAppDto model);

    @Mapping(target = "group", source = "groupName")
    public abstract ConfigEntryDto toDto(ConfigInfoEntity entity);

    @Mapping(target = "groupName", source = "group")
    @Mapping(target = "valueType", source = "valueType", defaultValue = "STRING")
    public abstract ConfigInfoEntity toEntity(ConfigEntryDto model);

    @Mapping(target = "groupName", source = "group")
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "createdDate", ignore = true)
    @Mapping(target = "lastModifiedBy", ignore = true)
    @Mapping(target = "lastModifiedDate", ignore = true)
    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    public abstract void merge(ConfigEntryDto model, @MappingTarget ConfigInfoEntity entity);

    /** Spring Auditable 的 Optional 在此映射为 DTO 可空字段。 */
    protected <T> T unwrap(Optional<T> value) {
        return value.orElse(null);
    }
}
