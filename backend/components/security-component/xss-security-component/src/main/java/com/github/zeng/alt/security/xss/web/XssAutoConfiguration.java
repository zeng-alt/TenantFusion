package com.github.zeng.alt.security.xss.web;

import com.github.zeng.alt.security.xss.XssJsonBody;
import com.github.zeng.alt.security.xss.XssTemplate;
import com.github.zeng.alt.security.xss.XssWebAutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.converter.HttpMessageConverters;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 为 Servlet MVC 装配共享的输入策略。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@AutoConfiguration(after = XssWebAutoConfiguration.class)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnClass(name = "org.springframework.web.servlet.DispatcherServlet")
@Import(XssBodyAdvice.class)
public class XssAutoConfiguration {
    @Bean
    @ConditionalOnProperty(prefix = "security.xss", name = "enabled", matchIfMissing = true)
    WebMvcConfigurer xssWebMvcConfigurer(XssTemplate template, XssJsonBody jsonBody) {
        return new WebMvcConfigurer() {
            @Override
            public void configureMessageConverters(HttpMessageConverters.ServerBuilder builder) {
                builder.configureMessageConvertersList(converters -> {
                    final var iterator = converters.listIterator();
                    while (iterator.hasNext()) {
                        if (iterator.next() instanceof JacksonJsonHttpMessageConverter json) {
                            iterator.previous();
                            iterator.add(new XssMvcJsonConverter(json, jsonBody));
                            iterator.next();
                        }
                    }
                });
            }

            @Override
            public void addInterceptors(InterceptorRegistry registry) {
                registry.addInterceptor(new XssRequestInterceptor(template));
            }
        };
    }
}
