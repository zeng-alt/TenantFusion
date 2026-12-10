package com.github.zeng.alt.security.xss.web;

import com.github.zeng.alt.security.xss.XssMode;
import com.github.zeng.alt.security.xss.XssTemplate;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.function.HandlerFunction;
import org.springframework.web.servlet.function.RouterFunctions;
import org.springframework.web.servlet.function.ServerRequest;

import java.util.Arrays;
import java.util.Map;

/**
 * 校验 MVC 注解和函数式路由上的请求参数。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
record XssRequestInterceptor(XssTemplate template) implements HandlerInterceptor {
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod) && !(handler instanceof HandlerFunction<?>)) {
            return true;
        }
        request.getParameterMap().forEach((name, values) -> Arrays.stream(values)
                .forEach(value -> template.apply(value, XssMode.PLAIN_TEXT, name)));
        if (request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE) instanceof Map<?, ?> variables) {
            variables.forEach((name, value) -> template.apply(value.toString(), XssMode.PLAIN_TEXT, name.toString()));
        }
        if (handler instanceof HandlerFunction<?>
                && request.getAttribute(RouterFunctions.REQUEST_ATTRIBUTE) instanceof ServerRequest routed) {
            routed.pathVariables().forEach((name, value) -> template.apply(value, XssMode.PLAIN_TEXT, name));
        }
        return true;
    }
}
