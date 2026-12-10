package com.github.zeng.alt.security.xss.reactive;

import com.github.zeng.alt.security.xss.XssInputException;
import org.springframework.core.Ordered;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.codec.HttpMessageWriter;
import org.springframework.http.codec.ServerCodecConfigurer;
import org.springframework.web.reactive.function.server.ServerResponse;
import org.springframework.web.reactive.result.view.ViewResolver;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebExceptionHandler;
import reactor.core.publisher.Mono;

import java.net.URI;
import java.util.List;

/**
 * 将控制器绑定前或函数式路由中的策略错误渲染为 ProblemDetail。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
record XssWebFluxExceptionHandler(ServerCodecConfigurer codecs)
        implements WebExceptionHandler, Ordered, ServerResponse.Context {
    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }

    @Override
    public Mono<Void> handle(ServerWebExchange exchange, Throwable failure) {
        if (!(failure instanceof XssInputException exception) || exchange.getResponse().isCommitted()) {
            return Mono.error(failure);
        }
        final ProblemDetail problem = exception.getBody();
        if (problem.getInstance() == null) {
            problem.setInstance(URI.create(exchange.getRequest().getURI().getRawPath()));
        }
        return ServerResponse.status(exception.getStatusCode()).contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyValue(problem).flatMap(response -> response.writeTo(exchange, this));
    }

    @Override
    public List<HttpMessageWriter<?>> messageWriters() {
        return codecs.getWriters();
    }

    @Override
    public List<ViewResolver> viewResolvers() {
        return List.of();
    }
}
