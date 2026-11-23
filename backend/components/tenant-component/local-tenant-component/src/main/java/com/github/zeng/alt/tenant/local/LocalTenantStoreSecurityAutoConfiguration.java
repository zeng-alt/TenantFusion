package com.github.zeng.alt.tenant.local;

import com.github.zeng.alt.feign.api.ServiceCallMode;
import com.github.zeng.alt.feign.security.ServiceCallRule;
import com.github.zeng.alt.feign.security.ServiceCallRulesCustomizer;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpMethod;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

/**
 * 本地租户元数据与运行连接的服务调用权限；凭据认证由公共 Feign 组件完成。
 *
 * @author zengJiaJun
 * @since 2026年10月02日
 * @version 1.0
 */
@AutoConfiguration(after = LocalTenantStoreWebAutoConfiguration.class)
@ConditionalOnWebApplication
@ConditionalOnProperty(prefix = "alt.tenant.store", name = "url")
public class LocalTenantStoreSecurityAutoConfiguration {
    @Bean
    public ServiceCallRulesCustomizer tenantServiceRules(TenantStoreProperties properties) {
        return rules -> {
            final var matchers = PathPatternRequestMatcher.withDefaults();
            rules.add(new ServiceCallRule(matchers.matcher(HttpMethod.GET, properties.getPath() + "/connections/{key}"),
                    ServiceCallMode.SERVICE, "tenant:connections"));
            rules.add(new ServiceCallRule(matchers.matcher(HttpMethod.GET, properties.getPath()),
                    ServiceCallMode.SERVICE, "tenant:read"));
            rules.add(new ServiceCallRule(matchers.matcher(HttpMethod.GET, properties.getPath() + "/{tenantId}"),
                    ServiceCallMode.SERVICE, "tenant:read"));
        };
    }
}
