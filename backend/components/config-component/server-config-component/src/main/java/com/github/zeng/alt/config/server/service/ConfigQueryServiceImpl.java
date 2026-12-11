package com.github.zeng.alt.config.server.service;

import com.github.zeng.alt.api.rest.PageQuery;
import com.github.zeng.alt.config.server.model.ConfigPageQuery;
import com.github.zeng.alt.config.server.model.ConfigPageVO;
import com.github.zeng.alt.config.server.model.ConfigParameterVO;
import com.github.zeng.alt.config.storage.ConfigStorageTemplate;
import com.github.zeng.alt.config.storage.model.ConfigEntryDto;
import io.vavr.control.Either;
import io.vavr.control.Option;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;

/**
 * 查询有效参数，父分类范围包含全部后代；分类计数不受当前筛选影响。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RequiredArgsConstructor
public class ConfigQueryServiceImpl implements ConfigQueryService {
    private final ConfigStorageTemplate storage;
    private final ConfigCategoryService categories;

    @Override
    public Either<String, ConfigPageVO> page(ConfigPageQuery query) {
        return categories.listIds(query.appCode(), query.categoryId()).flatMap(categoryIds ->
                storage.getApp(query.appCode()).toEither("配置空间不存在").map(app -> {
                    final List<ConfigEntryDto> configs = storage.listConfigs(app.appId()).stream()
                            .filter(config -> !"deleted".equals(config.status()))
                            .sorted(Comparator.comparing(ConfigEntryDto::configId)).toList();
                    final List<ConfigEntryDto> filtered = configs.stream().filter(config -> matches(config, query))
                            .filter(config -> categoryIds.isEmpty() || (config.categoryId() != null
                                    && categoryIds.contains(config.categoryId()))).toList();
                    return new ConfigPageVO(filtered.stream().skip(PageQuery.offset(query.page(), query.size()))
                            .limit(query.size()).map(ConfigParameterVO::new).toList(), filtered.size(),
                            configs.stream().collect(Collectors.groupingBy(config -> Option.of(config.categoryId())
                                    .getOrElse(0L), Collectors.counting())));
                }));
    }

    private boolean matches(ConfigEntryDto config, ConfigPageQuery query) {
        final String keyword = Option.of(query.keyword()).getOrElse("").trim().toLowerCase(Locale.ROOT);
        return (!StringUtils.hasText(query.group()) || query.group().equals(config.group()))
                && (config.dataId() + " " + Option.of(config.displayName()).getOrElse(""))
                        .toLowerCase(Locale.ROOT).contains(keyword);
    }
}
