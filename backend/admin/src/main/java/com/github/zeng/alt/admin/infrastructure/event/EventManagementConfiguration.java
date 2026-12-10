package com.github.zeng.alt.admin.infrastructure.event;

import com.github.zeng.alt.admin.infrastructure.config.PlatformConfigInterceptor;
import com.github.zeng.alt.event.jdbc.EventManagementApi;
import com.github.zeng.alt.security.api.AuthHelper;
import com.github.zeng.alt.security.core.properties.SecurityProperties;
import feign.Request;
import lombok.RequiredArgsConstructor;
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.openfeign.FeignClientBuilder;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.ImportRuntimeHints;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 使用既有平台管理员边界和共享凭据装配事件管理入口。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(EventManagementProperties.class)
@RegisterReflectionForBinding(EventServiceVO.class)
@ImportRuntimeHints(EventManagementRuntimeHints.class)
@RequiredArgsConstructor
public class EventManagementConfiguration implements WebMvcConfigurer {
    private final AuthHelper auth;
    private final SecurityProperties security;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new PlatformConfigInterceptor(auth, security)).addPathPatterns("/v1/events/**");
    }

    @Bean
    public EventRemoteTemplate eventRemoteTemplate(EventManagementProperties properties, ApplicationContext context) {
        return new EventRemoteTemplate(properties.getSources().entrySet().stream().collect(Collectors.toUnmodifiableMap(
                entry -> entry.getKey(), entry -> new FeignClientBuilder(context)
                        .forType(EventManagementApi.class, entry.getValue().getServiceId())
                        .contextId("event-management-" + entry.getKey())
                        .url(entry.getValue().getBaseUrl())
                        .customize(builder -> builder.options(
                                new Request.Options(2, TimeUnit.SECONDS, 10, TimeUnit.SECONDS, true)))
                        .build())));
    }
}
