package com.github.zeng.alt.config.server.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 配置管理生效方式；平台参数采用保存即生效，组件默认保留原发布语义。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Data
@ConfigurationProperties("config.server")
public class ConfigServerProperties {
    private boolean immediate;
}
