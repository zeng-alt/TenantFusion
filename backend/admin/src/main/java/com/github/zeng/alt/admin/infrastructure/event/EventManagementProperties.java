package com.github.zeng.alt.admin.infrastructure.event;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 事件管理接入服务，仅配置服务地址，不配置租户数据库连接。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Getter
@Setter
@Validated
@ConfigurationProperties("alt.event.management")
public class EventManagementProperties {
    private Map<@Pattern(regexp = "[a-z][a-z0-9-]*") String, @Valid Source> sources = new LinkedHashMap<>();

    /**
     * 一个内部事件服务。
     *
     * @author zeng-alt
     * @since 0.0.1-SNAPSHOT
     */
    @Getter
    @Setter
    public static class Source {
        @NotBlank
        private String name;
        @NotBlank
        private String serviceId;
        @NotBlank
        @Pattern(regexp = "https?://.+")
        private String baseUrl;
    }
}
