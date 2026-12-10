package com.github.zeng.alt.security.xss.reactive;

import com.github.zeng.alt.security.xss.XssJsonBody;
import com.github.zeng.alt.security.xss.XssMode;
import com.github.zeng.alt.security.xss.XssTemplate;
import org.springframework.core.MethodParameter;
import org.springframework.core.ResolvableType;
import org.springframework.core.codec.Hints;
import org.springframework.core.codec.StringDecoder;
import org.springframework.http.ReactiveHttpInputMessage;
import org.springframework.http.codec.DecoderHttpMessageReader;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.Map;

/**
 * 为 WebFlux 文本请求体及字符串分件应用字段策略。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
final class XssReactiveStringReader extends DecoderHttpMessageReader<String> {
    private static final String POLICY_HINT = XssReactiveStringReader.class.getName() + ".policy";

    private final XssTemplate template;

    XssReactiveStringReader(XssTemplate template) {
        super(StringDecoder.allMimeTypes());
        this.template = template;
    }

    @Override
    protected Map<String, Object> getReadHints(
            ResolvableType actualType, ResolvableType elementType, ServerHttpRequest request, ServerHttpResponse response
    ) {
        return actualType.getSource() instanceof MethodParameter parameter
                ? Hints.from(POLICY_HINT, XssJsonBody.textPolicy(parameter)) : Hints.none();
    }

    @Override
    public Flux<String> read(ResolvableType type, ReactiveHttpInputMessage input, Map<String, Object> hints) {
        final XssMode mode = policy(hints);
        return super.read(type, input, hints).map(value -> template.apply(value, mode, "body"));
    }

    @Override
    public Mono<String> readMono(ResolvableType type, ReactiveHttpInputMessage input, Map<String, Object> hints) {
        final XssMode mode = policy(hints);
        return super.readMono(type, input, hints).map(value -> template.apply(value, mode, "body"));
    }

    private XssMode policy(Map<String, Object> hints) {
        return (XssMode) hints.getOrDefault(POLICY_HINT, XssMode.PLAIN_TEXT);
    }
}
