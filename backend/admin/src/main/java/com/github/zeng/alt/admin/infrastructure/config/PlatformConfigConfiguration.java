package com.github.zeng.alt.admin.infrastructure.config;

import com.github.zeng.alt.security.api.AuthHelper;
import com.github.zeng.alt.security.core.properties.SecurityProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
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
        registry.addInterceptor(new PlatformConfigInterceptor(auth, properties)).addPathPatterns("/api/config/**");
    }
}
