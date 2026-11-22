package com.github.zeng.alt.config.server.service;

import com.github.zeng.alt.config.server.model.ConfigPageQuery;
import com.github.zeng.alt.config.server.model.ConfigPageVO;
import io.vavr.control.Either;

/**
 * 平台参数分页查询。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public interface ConfigQueryService {
    Either<String, ConfigPageVO> page(ConfigPageQuery query);
}
