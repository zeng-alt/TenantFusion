package com.github.zeng.alt.config.server.service;

import com.github.zeng.alt.config.ConfigException;
import com.github.zeng.alt.config.ConfigTemplate;
import com.github.zeng.alt.config.model.ConfigItemDTO;
import com.github.zeng.alt.config.server.mapper.ConfigMapper;
import com.github.zeng.alt.config.server.model.ConfigAppCmd;
import com.github.zeng.alt.config.server.model.ConfigCreateCmd;
import com.github.zeng.alt.config.server.model.ConfigUpdateCmd;
import com.github.zeng.alt.config.storage.ConfigStorageTemplate;
import com.github.zeng.alt.config.storage.model.ConfigAppDto;
import com.github.zeng.alt.config.storage.model.ConfigEntryDto;
import io.vavr.control.Either;
import io.vavr.control.Option;
import java.util.List;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class ConfigManageServiceImpl implements ConfigManageService {
    private final ConfigStorageTemplate storage;
    private final ConfigMapper mapper;
    private final ConfigValueValidator validator;
    private final ConfigStateHelper state;

    @Override
    public Either<String, ConfigAppDto> createApp(ConfigAppCmd command) {
        return storage.execute(() -> {
            if (storage.getApp(command.appCode()).isDefined()) {
                return Either.left("应用已存在: " + command.appCode());
            }
            return Either.right(storage.createApp(mapper.toApp(command)));
        });
    }

    @Override
    public Either<String, ConfigAppDto> getApp(String appCode) {
        return storage.getApp(appCode).toEither("应用不存在: " + appCode);
    }

    @Override
    public List<ConfigAppDto> listApps() {
        return storage.listApps();
    }

    @Override
    public Either<String, ConfigEntryDto> create(ConfigCreateCmd command) {
        final String type = validator.getType(command.valueType(), command.format());
        return validator.validate(command.content(), type).flatMap(ignored -> storage.execute(() ->
                getApp(command.appCode()).flatMap(app -> {
                    if (command.categoryId() != null && !storage.getCategory(command.categoryId())
                            .exists(category -> category.appId().equals(app.appId()))) {
                        return Either.left("所属分类不存在或不属于当前配置空间");
                    }
                    final String group = Option.of(command.group()).getOrElse(ConfigTemplate.DEFAULT_GROUP);
                    final var previous = storage.getConfig(app.appId(), command.dataId(), group);
                    if (previous.exists(config -> !"deleted".equals(config.status()))) {
                        return Either.left("配置已存在: " + command.dataId());
                    }
                    final var entry = mapper.toEntry(command).toBuilder().appId(app.appId()).valueType(type)
                            .displayName(Option.of(command.displayName()).getOrElse(command.dataId()))
                            .status("active").build();
                    return Either.right(previous.map(config -> storage.updateConfig(entry.toBuilder()
                            .configId(config.configId()).version(config.version()).build()))
                            .getOrElse(() -> storage.createConfig(entry)));
                }))).peek(config -> state.notifyChange(config.appId()));
    }

    @Override
    public Either<String, ConfigEntryDto> update(Long configId, ConfigUpdateCmd command) {
        return storage.execute(() -> storage.getConfig(configId).toEither("配置不存在: " + configId)
                .flatMap(config -> validator.validate(command.content(),
                        validator.getType(config.valueType(), config.format())).map(ignored ->
                            storage.updateConfig(config.toBuilder().content(command.content())
                                    .description(Option.of(command.description()).getOrElse(config.description()))
                                    .displayName(Option.of(command.displayName()).getOrElse(config.displayName()))
                                    .status("active").build())
                        ))).peek(config -> state.notifyChange(config.appId()));
    }

    @Override
    public Either<String, Long> delete(Long configId) {
        return storage.execute(() -> storage.deleteConfig(configId).toEither("配置不存在: " + configId))
                .peek(config -> state.notifyChange(config.appId())).map(ConfigEntryDto::configId);
    }

    @Override
    public ConfigEntryDto createConfig(
        Long appId,
        String dataId,
        String group,
        String content,
        String format,
        String description
    ) {
        return storage.getApp(appId).toEither("应用不存在: " + appId)
                .flatMap(app -> create(new ConfigCreateCmd(app.appCode(), dataId, group, content, format, description)))
                .getOrElseThrow(ConfigException::new);
    }

    @Override
    public ConfigEntryDto updateConfig(Long configId, String content, String description, String operator) {
        return update(configId, new ConfigUpdateCmd(content, description, operator)).getOrElseThrow(ConfigException::new);
    }

    @Override
    public ConfigEntryDto getConfig(Long appId, String dataId, String group) {
        return storage.getConfig(appId, dataId, Option.of(group).getOrElse(ConfigTemplate.DEFAULT_GROUP)).getOrNull();
    }

    @Override
    public List<ConfigItemDTO> getConfigs(Long appId, List<String> dataIds) {
        return storage.listConfigs(appId).stream().filter(config -> dataIds.contains(config.dataId())).map(mapper::toDto).toList();
    }

    @Override
    public List<ConfigItemDTO> getAllConfigs(Long appId) {
        return storage.listConfigs(appId).stream().map(mapper::toDto).toList();
    }

    @Override
    public List<ConfigEntryDto> listByAppId(Long appId) {
        return storage.listConfigs(appId);
    }

    @Override
    public void deleteConfig(Long configId) {
        delete(configId).getOrElseThrow(ConfigException::new);
    }

    @Override
    public ConfigItemDTO toDTO(ConfigEntryDto config) {
        return mapper.toDto(config);
    }
}
