package com.github.zeng.alt.config.server.model;

import com.github.zeng.alt.security.xss.XssMode;
import com.github.zeng.alt.security.xss.XssPolicy;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 配置管理命令。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record ConfigUpdateCmd(
    @XssPolicy(XssMode.STRUCTURED)
    @NotNull String content,
    @Size(max = 512) String description,
    String operator,
    @Size(max = 128) String displayName
) {
    public ConfigUpdateCmd(String content, String description, String operator) {
        this(content, description, operator, null);
    }
}
