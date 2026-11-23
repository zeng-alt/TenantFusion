package com.github.zeng.alt.config.jpa;

import com.github.zeng.alt.config.ConfigException;
import com.github.zeng.alt.config.storage.model.ConfigCategoryDto;
import com.github.zeng.alt.config.server.repository.ConfigCategoryRepository;
import com.github.zeng.alt.config.server.repository.ConfigAppRepository;
import com.github.zeng.alt.config.server.repository.ConfigInfoRepository;
import com.github.zeng.alt.config.storage.ConfigStorageTemplate;
import com.github.zeng.alt.config.storage.model.ConfigAppDto;
import com.github.zeng.alt.config.storage.model.ConfigEntryDto;
import io.vavr.control.Option;
import java.util.List;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.support.TransactionOperations;
import com.github.zeng.alt.config.jpa.mapper.JpaConfigMapper;

/**
 * 配置服务的默认 JPA 存储实现。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RequiredArgsConstructor
public class JpaConfigStorageTemplate implements ConfigStorageTemplate {
    private final ConfigAppRepository apps;
    private final ConfigInfoRepository configs;
    private final JpaConfigMapper mapper;
    private final TransactionOperations transactions;
    private final ConfigCategoryRepository categories;

    @Override
    public <T> T execute(Supplier<T> action) {
        return transactions.execute(status -> action.get());
    }

    @Override
    public List<ConfigCategoryDto> listCategories(Long appId) {
        return categories.findByAppIdOrderBySortOrderAscCategoryIdAsc(appId).stream().map(mapper::toDto).toList();
    }

    @Override
    public Option<ConfigCategoryDto> getCategory(Long categoryId) {
        return categories.findById(categoryId).map(mapper::toDto);
    }

    @Override
    public ConfigCategoryDto saveCategory(ConfigCategoryDto category) {
        return mapper.toDto(categories.saveAndFlush(mapper.toEntity(category)));
    }

    @Override
    public void deleteCategory(Long categoryId) { categories.deleteById(categoryId); }

    @Override
    public ConfigAppDto createApp(ConfigAppDto app) {
        return mapper.toDto(apps.save(mapper.toEntity(app)));
    }

    @Override
    public Option<ConfigAppDto> getApp(Long appId) {
        return apps.findById(appId).map(mapper::toDto);
    }

    @Override
    public Option<ConfigAppDto> getApp(String appCode) {
        return apps.findByAppCode(appCode).map(mapper::toDto);
    }

    @Override
    public List<ConfigAppDto> listApps() {
        return apps.findAll().stream().map(mapper::toDto).toList();
    }

    @Override
    public ConfigEntryDto createConfig(ConfigEntryDto config) {
        return mapper.toDto(configs.saveAndFlush(mapper.toEntity(config)));
    }

    @Override
    public Option<ConfigEntryDto> getConfig(Long configId) {
        return configs.findById(configId).map(mapper::toDto);
    }

    @Override
    public Option<ConfigEntryDto> getConfig(Long appId, String dataId, String group) {
        return configs.findByAppIdAndDataIdAndGroupName(appId, dataId, group).map(mapper::toDto);
    }

    @Override
    public List<ConfigEntryDto> listConfigs(Long appId) {
        return configs.findByAppId(appId).stream().map(mapper::toDto).toList();
    }

    @Override
    public List<ConfigEntryDto> listConfigs(List<Long> configIds) {
        return configs.findByIdIn(configIds).stream().map(mapper::toDto).toList();
    }

    @Override
    public ConfigEntryDto updateConfig(ConfigEntryDto config) {
        return configs.findById(config.configId()).map(entity -> {
            mapper.merge(config, entity);
            return mapper.toDto(configs.saveAndFlush(entity));
        }).getOrElseThrow(() -> new ConfigException("配置不存在: " + config.configId()));
    }

    @Override
    public Option<ConfigEntryDto> deleteConfig(Long configId) {
        return configs.findById(configId).map(entity -> {
            entity.setStatus("deleted");
            return mapper.toDto(configs.saveAndFlush(entity));
        });
    }
}
