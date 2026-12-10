package com.github.zeng.alt.event.jdbc;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * 服务级事件存储配置；框架原生 schema 配置应引用同一个 schema。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Getter
@Setter
@Validated
@ConfigurationProperties("alt.event.store")
public class EventStoreProperties {
    @NotBlank
    @Pattern(regexp = "[a-z][a-z0-9_]{0,62}")
    private String schema = "event_center";
    @NotBlank
    private String tenantId = "master";
    @Pattern(regexp = "[a-z0-9_]*")
    private String tablePrefix = "";
    private boolean migrationEnabled = true;
    private boolean migrateLegacyTables = false;
}
