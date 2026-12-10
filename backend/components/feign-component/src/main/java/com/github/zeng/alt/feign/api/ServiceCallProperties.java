package com.github.zeng.alt.feign.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.time.Duration;
import java.util.List;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * 共享凭据及可选调用策略；服务身份自动使用 spring.application.name。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Getter
@Setter
@Validated
@ConfigurationProperties("feign.service")
public class ServiceCallProperties {
    private boolean enabled = true;
    private String sharedCredential = "";
    private Duration ticketTtl = Duration.ofSeconds(60);
    private String ticketPrefix = "feign:user-ticket:";
    private List<@Valid RuleProperties> rules = List.of();

    /**
     * 可声明的接口规则；数据租户上下文通过 ServiceCallRulesCustomizer 贡献。
     *
     * @author zeng-alt
     * @since 0.0.1-SNAPSHOT
     */
    @Getter
    @Setter
    public static class RuleProperties {
        @NotBlank
        private String method;
        @NotBlank
        private String path;
        private ServiceCallMode mode = ServiceCallMode.USER;
    }
}
