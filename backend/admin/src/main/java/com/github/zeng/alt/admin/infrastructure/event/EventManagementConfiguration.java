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
import org.springframework.cloud.openfeign.FeignClientSpecification;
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
    private static final String EVENT_CONTEXT_ID = "event-management";

    private final AuthHelper auth;
    private final SecurityProperties security;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new PlatformConfigInterceptor(auth, security)).addPathPatterns("/v1/events/**");
    }

    /** 让 OpenFeign 在 AOT 阶段生成共享子上下文，运行时仍按事件源分别构造调用目标。 */
    @Bean
    public static FeignClientSpecification eventManagementFeignSpecification() {
        // default 表示没有需要 OpenFeign 额外注册的声明式客户端 Bean。
        return new FeignClientSpecification(EVENT_CONTEXT_ID, "default", new Class<?>[0]);
    }

    @Bean
    public EventRemoteTemplate eventRemoteTemplate(EventManagementProperties properties, ApplicationContext context) {
        return new EventRemoteTemplate(properties.getSources().entrySet().stream().collect(Collectors.toUnmodifiableMap(
                entry -> entry.getKey(), entry -> new FeignClientBuilder(context)
                        .forType(EventManagementApi.class, entry.getValue().getServiceId())
                        .contextId(EVENT_CONTEXT_ID)
                        .url(entry.getValue().getBaseUrl())
                        .customize(builder -> builder.options(
                                new Request.Options(2, TimeUnit.SECONDS, 10, TimeUnit.SECONDS, true)))
                        .build())));
    }
}
