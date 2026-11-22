package com.github.zeng.alt.config.storage.model;

import java.time.LocalDateTime;
import lombok.Builder;

/**
 * 平台配置分类及稳定分组标识。
 *
 * @param categoryId 分类编号
 * @param appId 内部所属应用
 * @param parentId 父分类；为空时是顶级分类
 * @param name 分类名称
 * @param group 稳定的参数分组标识，重命名和调整父级不改变它
 * @param sortOrder 同级排序
 * @param createdBy 创建人
 * @param createdDate 创建时间
 * @param lastModifiedBy 修改人
 * @param lastModifiedDate 修改时间
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Builder(toBuilder = true)
public record ConfigCategoryDto(
    Long categoryId,
    Long appId,
    Long parentId,
    String name,
    String group,
    Integer sortOrder,
    String createdBy,
    LocalDateTime createdDate,
    String lastModifiedBy,
    LocalDateTime lastModifiedDate
) {
}
