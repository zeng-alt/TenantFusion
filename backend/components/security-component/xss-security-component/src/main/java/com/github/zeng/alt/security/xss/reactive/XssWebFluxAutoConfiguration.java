package com.github.zeng.alt.security.xss.reactive;

import com.github.zeng.alt.security.xss.XssJsonBody;
import com.github.zeng.alt.security.xss.XssTemplate;
import com.github.zeng.alt.security.xss.XssWebAutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.codec.ServerCodecConfigurer;
import org.springframework.web.reactive.config.WebFluxConfigurer;
import org.springframework.web.reactive.function.server.support.HandlerFunctionAdapter;
import org.springframework.web.reactive.result.method.annotation.RequestMappingHandlerAdapter;
import tools.jackson.databind.json.JsonMapper;

/**
 * 为 WebFlux 装配共享的输入策略。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@AutoConfiguration(after = XssWebAutoConfiguration.class)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.REACTIVE)
@ConditionalOnClass(name = "org.springframework.web.reactive.DispatcherHandler")
@ConditionalOnProperty(prefix = "security.xss", name = "enabled", matchIfMissing = true)
public class XssWebFluxAutoConfiguration {
    @Bean
    @Order(Ordered.LOWEST_PRECEDENCE)
    WebFluxConfigurer xssWebFluxConfigurer(XssTemplate template, JsonMapper mapper, XssJsonBody jsonBody) {
        return new WebFluxConfigurer() {
            @Override
            public void configureHttpMessageCodecs(ServerCodecConfigurer configurer) {
                configurer.defaultCodecs().jacksonJsonDecoder(new XssJacksonJsonDecoder(mapper, jsonBody));
                configurer.customCodecs().registerWithDefaultConfig(new XssReactiveStringReader(template));
            }
        };
    }

    @Bean
    XssReactiveHandlerAdapter xssReactiveHandlerAdapter(
            XssTemplate template, RequestMappingHandlerAdapter controllers, HandlerFunctionAdapter functions
    ) {
        return new XssReactiveHandlerAdapter(template, controllers, functions);
    }

    @Bean
    XssWebFluxExceptionHandler xssWebFluxExceptionHandler(ServerCodecConfigurer codecs) {
        return new XssWebFluxExceptionHandler(codecs);
    }
}
