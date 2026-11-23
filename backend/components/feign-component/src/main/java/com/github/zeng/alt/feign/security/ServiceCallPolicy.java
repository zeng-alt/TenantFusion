package com.github.zeng.alt.feign.security;

import com.github.zeng.alt.feign.api.ServiceCall;
import io.vavr.control.Option;
import io.vavr.control.Try;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * 先匹配贡献的窄规则，再读取 Controller 方法或类上的 ServiceCall 声明。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RequiredArgsConstructor
public class ServiceCallPolicy {
    private final List<ServiceCallRule> rules;
    private final ObjectProvider<RequestMappingHandlerMapping> mappings;

    public Option<ServiceCallRule> resolve(HttpServletRequest request) {
        return Option.ofOptional(rules.stream().filter(rule -> rule.matcher().matches(request)).findFirst())
                .orElse(() -> mappings.orderedStream().map(mapping -> Try.of(() -> Option.of(mapping.getHandler(request)))
                        .getOrElse(Option.none()))
                        .flatMap(Option::toJavaStream).filter(chain -> chain.getHandler() instanceof HandlerMethod)
                        .map(chain -> (HandlerMethod) chain.getHandler())
                        .map(handler -> Option.of(AnnotatedElementUtils.findMergedAnnotation(handler.getMethod(), ServiceCall.class))
                                .orElse(() -> Option.of(AnnotatedElementUtils.findMergedAnnotation(
                                        handler.getBeanType(), ServiceCall.class))))
                        .flatMap(Option::toJavaStream).filter(annotation -> !annotation.scope().isBlank())
                        .findFirst().map(annotation -> new ServiceCallRule(ignored -> true, annotation.mode(), annotation.scope()))
                        .map(Option::of).orElseGet(Option::none));
    }
}
