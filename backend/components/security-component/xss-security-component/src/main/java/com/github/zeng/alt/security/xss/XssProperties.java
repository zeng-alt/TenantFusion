package com.github.zeng.alt.security.xss;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * HTTP 输入防护配置。
 *
 * @param enabled 是否启用 MVC 和动态字段的输入检查
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@ConfigurationProperties("security.xss")
public record XssProperties(@DefaultValue("true") boolean enabled) {
}
