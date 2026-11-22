package com.github.zeng.alt.config.server.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 配置分类维护命令。
 *
 * @param appCode 内部所属应用
 * @param parentId 父分类编号；为空表示顶级
 * @param name 分类名称
 * @param sortOrder 同级排序
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record ConfigCategoryCmd(
    @NotBlank String appCode,
    Long parentId,
    @NotBlank @Size(max = 128) String name,
    Integer sortOrder
) {
}
