package com.github.zeng.alt.config.server.model;

import com.github.zeng.alt.security.xss.XssMode;
import com.github.zeng.alt.security.xss.XssPolicy;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 配置管理命令。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public record ConfigCreateCmd(
    @NotBlank String appCode,
    @NotBlank @Size(max = 255) String dataId,
    @Size(min = 1, max = 128) @Pattern(regexp = "(?s).*\\S.*") String group,
    @XssPolicy(XssMode.STRUCTURED)
    @NotNull String content,
    @Size(max = 32) String format,
    @Size(max = 512) String description,
    @Size(max = 128) String displayName,
    @Pattern(regexp = "STRING|INTEGER|DECIMAL|BOOLEAN|JSON") String valueType,
    Long categoryId
) {
    public ConfigCreateCmd(
        String appCode, String dataId, String group, String content, String format, String description,
        String displayName, String valueType
    ) {
        this(appCode, dataId, group, content, format, description, displayName, valueType, null);
    }

    public ConfigCreateCmd(String appCode, String dataId, String group, String content, String format, String description) {
        this(appCode, dataId, group, content, format, description, dataId, "json".equals(format) ? "JSON" : "STRING");
    }
}
