package com.github.zeng.alt.config.server.model;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

/**
 * 平台参数分页及分类范围。
 *
 * @param appCode 内部配置空间
 * @param group 兼容既有分组；为空表示不限制
 * @param keyword 参数名称或配置键关键词
 * @param page 从 1 开始的页码
 * @param size 每页条数
 * @param categoryId 所选分类，包含全部后代；为空时不限制
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record ConfigPageQuery(
    @NotBlank String appCode,
    String group,
    String keyword,
    @Min(1) Integer page,
    @Min(1) @Max(100) Integer size,
    Long categoryId
) {
    public ConfigPageQuery {
        page = page == null ? 1 : page;
        size = size == null ? 20 : size;
    }
}
