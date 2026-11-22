package com.github.zeng.alt.config.server.service;

import com.github.zeng.alt.config.server.model.ConfigCategoryCmd;
import com.github.zeng.alt.config.storage.model.ConfigCategoryDto;
import io.vavr.control.Either;
import java.util.List;
import java.util.Set;

/**
 * 配置分类树的管理及子树范围查询。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public interface ConfigCategoryService {
    Either<String, List<ConfigCategoryDto>> list(String appCode);

    Either<String, ConfigCategoryDto> create(ConfigCategoryCmd command);

    Either<String, ConfigCategoryDto> update(Long categoryId, ConfigCategoryCmd command);

    Either<String, Long> delete(Long categoryId);

    /** 返回分类及所有后代的分类编号；未选择分类时返回空集合，表示不限制。 */
    Either<String, Set<Long>> listIds(String appCode, Long categoryId);
}
