package com.github.zeng.alt.config.server.model;

import java.util.List;
import java.util.Map;

/**
 * 参数分页与分类数量。
 *
 * @param records 当前页参数
 * @param total 筛选后的总数
 * @param categoryCounts 各分类直属参数数量，0 表示未分类
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record ConfigPageVO(
    List<ConfigParameterVO> records,
    long total,
    Map<Long, Long> categoryCounts
) {
}
