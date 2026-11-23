package com.github.zeng.alt.config.server.service;

import com.github.zeng.alt.config.event.ConfigDataChangedEvent;
import com.github.zeng.alt.config.model.ConfigItemDTO;
import com.github.zeng.alt.config.server.mapper.ConfigMapper;
import com.github.zeng.alt.config.storage.ConfigStorageTemplate;
import io.vavr.control.Either;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;

/**
 * 当前有效配置及提交后的刷新通知。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RequiredArgsConstructor
public class ConfigStateHelper {
    private final ConfigStorageTemplate storage;
    private final ConfigMapper mapper;
    private final ApplicationEventPublisher publisher;

    public Either<String, List<ConfigItemDTO>> getAll(String appCode) {
        return storage.getApp(appCode).toEither("应用不存在: " + appCode)
                .map(app -> current(app.appId(), app.appCode()));
    }

    /** 自有事务提交后调用；若加入外层事务，组件监听器等待外层提交。 */
    public void notifyChange(Long appId) {
        storage.getApp(appId).peek(app -> publisher.publishEvent(
            new ConfigDataChangedEvent(this, app.appCode(), current(appId, app.appCode()))
        ));
    }

    private List<ConfigItemDTO> current(Long appId, String appCode) {
        return storage.listConfigs(appId).stream().filter(config -> !"deleted".equals(config.status()))
                .map(config -> mapper.toDto(config, appCode)).toList();
    }
}
