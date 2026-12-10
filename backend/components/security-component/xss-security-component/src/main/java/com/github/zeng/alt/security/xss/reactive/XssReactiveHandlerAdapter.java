package com.github.zeng.alt.security.xss.reactive;

import com.github.zeng.alt.security.xss.XssMode;
import com.github.zeng.alt.security.xss.XssTemplate;
import org.springframework.core.Ordered;
import org.springframework.http.MediaType;
import org.springframework.util.MultiValueMap;
import org.springframework.web.reactive.HandlerAdapter;
import org.springframework.web.reactive.HandlerMapping;
import org.springframework.web.reactive.HandlerResult;
import org.springframework.web.reactive.function.server.support.HandlerFunctionAdapter;
import org.springframework.web.reactive.result.method.annotation.RequestMappingHandlerAdapter;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.Map;
import java.util.Objects;

/**
 * 在路由匹配后校验 WebFlux 的路径、查询和表单参数。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
record XssReactiveHandlerAdapter(
        XssTemplate template,
        RequestMappingHandlerAdapter controllers,
        HandlerFunctionAdapter functions
) implements HandlerAdapter, Ordered {
    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }

    @Override
    public boolean supports(Object handler) {
        return controllers.supports(handler) || functions.supports(handler);
    }

    @Override
    public Mono<HandlerResult> handle(ServerWebExchange exchange, Object handler) {
        return Mono.defer(() -> {
            validateParams(exchange.getRequest().getQueryParams());
            final Map<String, String> variables = exchange.getAttributeOrDefault(
                    HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE, Map.of());
            variables.forEach((name, value) -> template.apply(value, XssMode.PLAIN_TEXT, name));
            final HandlerAdapter delegate = controllers.supports(handler) ? controllers : functions;
            return validateForm(exchange).then(Mono.defer(() -> delegate.handle(exchange, handler)));
        });
    }

    private Mono<Void> validateForm(ServerWebExchange exchange) {
        final MediaType mediaType = exchange.getRequest().getHeaders().getContentType();
        if (!MediaType.APPLICATION_FORM_URLENCODED.isCompatibleWith(mediaType)) {
            return Mono.empty();
        }
        return exchange.getFormData().doOnNext(this::validateParams).then();
    }

    private void validateParams(MultiValueMap<String, String> params) {
        params.forEach((name, values) -> values.stream().filter(Objects::nonNull)
                .forEach(value -> template.apply(value, XssMode.PLAIN_TEXT, name)));
    }
}
