package com.github.zeng.alt.security.data.core;

import lombok.Data;
import lombok.experimental.Accessors;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 数据权限声明式配置；管理员全量访问必须显式开启。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Data
@Accessors(chain = true)
@ConfigurationProperties(prefix = "security.data-permission")
public class DataPermissionProperties {
    private boolean administratorAll;
}
