package com.github.zeng.alt.config.server.model;

import com.github.zeng.alt.config.storage.model.ConfigEntryDto;

/**
 * 参数列表条目。
 *
 * @param config 参数内容及所属分类
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record ConfigParameterVO(ConfigEntryDto config) {
}
