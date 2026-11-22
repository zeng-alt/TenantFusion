package com.github.zeng.alt.config.server.repository;

import com.github.zeng.alt.config.server.entity.ConfigCategoryEntity;
import com.github.zeng.alt.domain.base.BaseRepository;
import java.util.List;

/**
 * 平台配置分类查询。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public interface ConfigCategoryRepository extends BaseRepository<ConfigCategoryEntity, Long> {
    ConfigCategoryEntity saveAndFlush(ConfigCategoryEntity entity);

    List<ConfigCategoryEntity> findByAppIdOrderBySortOrderAscCategoryIdAsc(Long appId);
}
