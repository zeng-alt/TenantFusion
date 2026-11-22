package com.github.zeng.alt.config.jdbc;

import com.github.zeng.alt.config.ConfigException;
import com.github.zeng.alt.config.storage.model.ConfigCategoryDto;
import io.vavr.control.Option;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * 配置分类树的 JDBC 存储。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RequiredArgsConstructor
final class JdbcConfigCategoryRepository {
    private static final String SELECT = """
            SELECT category_id, app_id, parent_id, name, group_name AS "group", sort_order,
                   created_by, created_date, last_modified_by, last_modified_date FROM sys_config_category
            """;
    private final JdbcConfigRepositoryHelper jdbc;

    Option<ConfigCategoryDto> get(Long id) {
        return jdbc.get(SELECT + " WHERE category_id = :id", Map.of("id", id), ConfigCategoryDto.class);
    }

    List<ConfigCategoryDto> list(Long appId) {
        return jdbc.list(SELECT + " WHERE app_id = :app ORDER BY sort_order, category_id",
                Map.of("app", appId), ConfigCategoryDto.class);
    }

    ConfigCategoryDto save(ConfigCategoryDto category) {
        if (category.categoryId() == null) {
            final long id = jdbc.create("""
                    INSERT INTO sys_config_category
                        (app_id, parent_id, name, group_name, sort_order, created_by, created_date,
                         last_modified_by, last_modified_date)
                    VALUES (:appId, :parentId, :name, :group, :sortOrder, :createdBy, CURRENT_TIMESTAMP,
                            :lastModifiedBy, CURRENT_TIMESTAMP)
                    """, category, "category_id");
            return get(id).getOrElseThrow(() -> new ConfigException("分类写入后无法读取"));
        }
        jdbc.update("""
                UPDATE sys_config_category SET parent_id = :parentId, name = :name, sort_order = :sortOrder,
                    last_modified_by = :lastModifiedBy, last_modified_date = CURRENT_TIMESTAMP
                WHERE category_id = :categoryId
                """, category);
        return get(category.categoryId()).getOrElseThrow(() -> new ConfigException("分类不存在"));
    }

    void delete(Long id) {
        jdbc.update("DELETE FROM sys_config_category WHERE category_id = :categoryId",
                ConfigCategoryDto.builder().categoryId(id).build());
    }
}
