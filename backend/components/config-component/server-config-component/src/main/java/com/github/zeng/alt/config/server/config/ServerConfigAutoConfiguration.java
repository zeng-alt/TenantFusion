package com.github.zeng.alt.config.server.config;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import com.github.zeng.alt.config.ConfigSourceTemplate;
import com.github.zeng.alt.config.server.aot.ConfigServerRuntimeHints;
import org.springframework.context.annotation.ImportRuntimeHints;
import com.github.zeng.alt.config.storage.ConfigStorageTemplate;
import com.github.zeng.alt.config.server.controller.ConfigClientController;
import com.github.zeng.alt.config.server.controller.ConfigLongPollController;
import com.github.zeng.alt.config.server.controller.ConfigManageController;
import com.github.zeng.alt.config.server.listener.ConfigLongPollManager;
import com.github.zeng.alt.config.server.mapper.ConfigMapper;
import com.github.zeng.alt.config.server.mapper.ConfigMapperImpl;
import com.github.zeng.alt.config.server.service.ConfigManageService;
import com.github.zeng.alt.config.server.service.ConfigManageServiceImpl;
import org.springframework.beans.factory.ObjectProvider;
import com.github.zeng.alt.config.server.controller.ConfigQueryController;
import com.github.zeng.alt.config.server.controller.ConfigCategoryController;
import com.github.zeng.alt.config.server.service.ConfigCategoryService;
import com.github.zeng.alt.config.server.service.ConfigCategoryServiceImpl;
import com.github.zeng.alt.config.server.service.ConfigQueryService;
import com.github.zeng.alt.config.server.service.ConfigQueryServiceImpl;
import com.github.zeng.alt.config.server.service.ConfigStateHelper;
import com.github.zeng.alt.config.server.service.ConfigValueValidator;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;

@AutoConfiguration
@ImportRuntimeHints(ConfigServerRuntimeHints.class)
@ConditionalOnProperty(prefix = "config.server", name = "enabled", havingValue = "true", matchIfMissing = true)
public class ServerConfigAutoConfiguration {
    @Bean
    @ConditionalOnMissingBean(ConfigMapper.class)
    public ConfigMapper configMapper() {
        return new ConfigMapperImpl();
    }

    @Bean
    @ConditionalOnMissingBean
    public ConfigValueValidator configValueValidator(ObjectProvider<ObjectMapper> mappers) {
        return new ConfigValueValidator(mappers.getIfAvailable(() -> JsonMapper.builder().findAndAddModules().build()));
    }

    @Bean
    @ConditionalOnMissingBean
    public ConfigStateHelper configStateHelper(
        ConfigStorageTemplate storage, ConfigMapper mapper, ApplicationEventPublisher publisher
    ) {
        return new ConfigStateHelper(storage, mapper, publisher);
    }

    @Bean
    @ConditionalOnMissingBean
    public ConfigQueryService configQueryService(ConfigStorageTemplate storage, ConfigCategoryService categories) {
        return new ConfigQueryServiceImpl(storage, categories);
    }

    @Bean
    @ConditionalOnMissingBean
    public ConfigCategoryService configCategoryService(ConfigStorageTemplate storage) {
        return new ConfigCategoryServiceImpl(storage);
    }

    @Bean
    @ConditionalOnMissingBean
    public ConfigCategoryController configCategoryController(ConfigCategoryService categories) {
        return new ConfigCategoryController(categories);
    }

    @Bean
    @ConditionalOnMissingBean
    public ConfigQueryController configQueryController(ConfigQueryService queries) {
        return new ConfigQueryController(queries);
    }

    @Bean
    @ConditionalOnMissingBean(ConfigManageService.class)
    public ConfigManageService configManageService(
        ConfigStorageTemplate storage, ConfigMapper mapper, ConfigValueValidator validator, ConfigStateHelper state
    ) {
        return new ConfigManageServiceImpl(storage, mapper, validator, state);
    }

    @Bean
    @ConditionalOnMissingBean(ConfigSourceTemplate.class)
    public ConfigSourceTemplate configSourceTemplate(ConfigStateHelper state) {
        return state::getAll;
    }

    @Bean
    @ConditionalOnMissingBean
    public ConfigLongPollManager configLongPollManager() {
        return new ConfigLongPollManager();
    }

    @Bean
    @ConditionalOnMissingBean
    public ConfigClientController configClientController(ConfigSourceTemplate source) {
        return new ConfigClientController(source);
    }

    @Bean
    @ConditionalOnMissingBean
    public ConfigManageController configManageController(ConfigManageService manage) {
        return new ConfigManageController(manage);
    }

    @Bean
    @ConditionalOnMissingBean
    public ConfigLongPollController configLongPollController(ConfigLongPollManager manager) {
        return new ConfigLongPollController(manager);
    }
}
