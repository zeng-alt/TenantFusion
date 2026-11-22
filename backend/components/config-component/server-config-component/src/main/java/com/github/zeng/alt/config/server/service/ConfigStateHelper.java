package com.github.zeng.alt.config.server.service;

import com.github.zeng.alt.config.event.ConfigDataChangedEvent;
import com.github.zeng.alt.config.model.ConfigItemDTO;
import com.github.zeng.alt.config.server.config.ConfigServerProperties;
import com.github.zeng.alt.config.storage.ConfigStorageTemplate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;

/**
 * 配置生效视图和提交后的刷新通知；即时模式不创建发布快照。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RequiredArgsConstructor
public class ConfigStateHelper {
    private final ConfigStorageTemplate storage;
    private final ConfigSnapshotHelper snapshots;
    private final ConfigServerProperties properties;
    private final ApplicationEventPublisher publisher;

    public boolean isImmediate() { return properties.isImmediate(); }

    public List<ConfigItemDTO> current(Long appId, String appCode) {
        if (isImmediate()) {
            return storage.listConfigs(appId).stream().filter(config -> !"deleted".equals(config.status()))
                    .map(config -> snapshots.toDto(config, appCode)).toList();
        }
        return storage.getLatestRelease(appId).map(release -> snapshots.read(release.snapshot())).getOrElse(List.of());
    }

    /** 自有事务提交后调用；若加入外层事务，组件监听器等待外层提交。 */
    public void notifyChange(Long appId) {
        if (isImmediate()) {
            storage.getApp(appId).peek(app -> publisher.publishEvent(
                new ConfigDataChangedEvent(this, app.appCode(), current(appId, app.appCode()))
            ));
        }
    }
}
