package com.github.zeng.alt.security.xss.reactive;

import com.github.zeng.alt.security.xss.XssJsonBody;
import com.github.zeng.alt.security.xss.XssMode;
import org.reactivestreams.Publisher;
import org.springframework.core.MethodParameter;
import org.springframework.core.ResolvableType;
import org.springframework.core.codec.CodecException;
import org.springframework.core.codec.DecodingException;
import org.springframework.core.codec.Hints;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.codec.json.JacksonJsonDecoder;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.util.MimeType;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectReader;
import tools.jackson.databind.exc.InvalidDefinitionException;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.util.TokenBuffer;

import java.util.List;
import java.util.Map;

/**
 * 应用共享字段策略，再将 WebFlux 解析出的 JSON 值绑定到业务类型。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
final class XssJacksonJsonDecoder extends JacksonJsonDecoder {
    private static final String READ_TOKENS_HINT = XssJacksonJsonDecoder.class.getName() + ".readTokens";
    private static final String PARAMETER_HINT = XssJacksonJsonDecoder.class.getName() + ".parameter";

    private final XssJsonBody jsonBody;

    XssJacksonJsonDecoder(JsonMapper mapper, XssJsonBody jsonBody) {
        super(mapper);
        this.jsonBody = jsonBody;
    }

    @Override
    public Map<String, Object> getDecodeHints(
            ResolvableType actualType, ResolvableType elementType, ServerHttpRequest request, ServerHttpResponse response
    ) {
        final Map<String, Object> hints = super.getDecodeHints(actualType, elementType, request, response);
        return actualType.getSource() instanceof MethodParameter parameter
                ? Hints.merge(hints, PARAMETER_HINT, parameter) : hints;
    }

    @Override
    public Flux<Object> decode(
            Publisher<DataBuffer> input, ResolvableType type, MimeType mimeType, Map<String, Object> hints
    ) {
        final Binding binding = binding(type, mimeType, hints);
        return super.decode(input, type, mimeType, Hints.merge(hints, READ_TOKENS_HINT, true))
                .mapNotNull(value -> bind((TokenBuffer) value, binding));
    }

    @Override
    public Mono<Object> decodeToMono(
            Publisher<DataBuffer> input, ResolvableType type, MimeType mimeType, Map<String, Object> hints
    ) {
        final Binding binding = binding(type, mimeType, hints);
        return super.decodeToMono(input, type, mimeType, Hints.merge(hints, READ_TOKENS_HINT, true))
                .mapNotNull(value -> bind((TokenBuffer) value, binding));
    }

    @Override
    protected ObjectReader customizeReader(ObjectReader reader, ResolvableType type, Map<String, Object> hints) {
        // 保留 Spring 的 JSON/NDJSON 分帧和缓冲上限，逐项校验后再执行 DTO 绑定。
        return hints != null && hints.containsKey(READ_TOKENS_HINT)
                ? reader.forType(TokenBuffer.class).with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS) : reader;
    }

    private Binding binding(ResolvableType type, MimeType mimeType, Map<String, Object> hints) {
        final JsonMapper mapper = selectMapper(type, mimeType);
        final MethodParameter parameter = hints != null && hints.get(PARAMETER_HINT) instanceof MethodParameter declared
                ? declared : getParameter(type);
        final JavaType target = getJavaType(type.getType(), parameter == null ? null : parameter.getContainingClass());
        final ObjectReader reader = mapper.readerFor(target);
        final Object view = hints == null ? null : hints.get(JSON_VIEW_HINT);
        final Map<List<String>, XssMode> policies = parameter == null ? Map.of() : XssJsonBody.endpointPolicies(parameter);
        return new Binding(target, view instanceof Class<?> jsonView ? reader.withView(jsonView) : reader, policies);
    }

    private Object bind(TokenBuffer tokens, Binding binding) {
        final TokenBuffer sanitized = jsonBody.validateTokens(tokens, binding.target(), binding.policies());
        try {
            return binding.reader().readValue(sanitized);
        } catch (InvalidDefinitionException exception) {
            throw new CodecException("JSON type definition error: " + exception.getType(), exception);
        } catch (JacksonException exception) {
            throw new DecodingException("JSON decoding error: " + exception.getOriginalMessage(), exception);
        }
    }

    private record Binding(JavaType target, ObjectReader reader, Map<List<String>, XssMode> policies) {
    }
}
