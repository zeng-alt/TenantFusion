package com.github.zeng.alt.admin.infrastructure.config;

import com.github.zeng.alt.feign.api.ServiceCallMode;
import com.github.zeng.alt.feign.security.ServiceCallRule;
import com.github.zeng.alt.feign.security.ServiceCallRulesCustomizer;
import com.github.zeng.alt.security.api.AuthHelper;
import com.github.zeng.alt.security.core.properties.SecurityProperties;
import io.vavr.control.Option;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 复用配置组件，贡献平台权限边界。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Configuration(proxyBeanMethods = false)
@RequiredArgsConstructor
public class PlatformConfigConfiguration implements WebMvcConfigurer {
    private final AuthHelper auth;
    private final SecurityProperties properties;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new PlatformConfigInterceptor(auth, properties))
                .addPathPatterns("/api/config/admin/**", "/api/service-credentials/**");
    }

    @Bean
    public ServiceCallRulesCustomizer configServiceRules() {
        return rules -> {
            final var matchers = PathPatternRequestMatcher.withDefaults();
            List.of(
                matchers.matcher(HttpMethod.GET, "/api/config/fetch"),
                matchers.matcher(HttpMethod.GET, "/api/config/fetch/{dataId}"),
                matchers.matcher(HttpMethod.POST, "/api/config/listener")
            ).forEach(matcher -> rules.add(new ServiceCallRule(
                matcher,
                ServiceCallMode.SERVICE,
                "config:read",
                (client, request) -> client.resources().getOrDefault("apps", Set.of())
                        .contains(request.getParameter("appCode")),
                request -> Option.none()
            )));
        };
    }
}
