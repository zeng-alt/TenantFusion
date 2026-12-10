package com.github.zeng.alt.security.xss.web;

import com.fasterxml.jackson.annotation.JsonView;
import com.github.zeng.alt.security.xss.XssInputException;
import com.github.zeng.alt.security.xss.XssJsonBody;
import com.github.zeng.alt.security.xss.XssMode;
import org.springframework.core.MethodParameter;
import org.springframework.core.ResolvableType;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConversionException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.util.StreamUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.exc.InvalidDefinitionException;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.util.TokenBuffer;

import java.io.IOException;
import java.io.InputStreamReader;
import java.util.List;
import java.util.Map;

/**
 * 为 MVC 注解和函数式路由提供带 XSS 校验的 JSON 请求绑定。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
final class XssMvcJsonConverter extends JacksonJsonHttpMessageConverter {
    private final JacksonJsonHttpMessageConverter delegate;
    private final XssJsonBody jsonBody;

    XssMvcJsonConverter(JacksonJsonHttpMessageConverter delegate, XssJsonBody jsonBody) {
        super(delegate.getMapper());
        this.delegate = delegate;
        this.jsonBody = jsonBody;
    }

    @Override
    public boolean canRead(ResolvableType type, MediaType mediaType) {
        return delegate.canRead(type, mediaType);
    }

    @Override
    public List<MediaType> getSupportedMediaTypes() {
        return delegate.getSupportedMediaTypes();
    }

    @Override
    public List<MediaType> getSupportedMediaTypes(Class<?> type) {
        return delegate.getSupportedMediaTypes(type);
    }

    @Override
    public boolean canWrite(ResolvableType type, Class<?> valueClass, MediaType mediaType) {
        return false;
    }

    @Override
    public Object read(ResolvableType type, HttpInputMessage input, Map<String, Object> hints) throws IOException {
        final MethodParameter parameter = type.getSource() instanceof MethodParameter source ? source
                : hints == null ? null : (MethodParameter) hints.get(XssBodyAdvice.PARAMETER_HINT);
        final Class<?> context = parameter != null ? parameter.getContainingClass()
                : hints == null ? null : (Class<?>) hints.get("contextClass");
        final Class<?> view = hints == null ? null : (Class<?>) hints.get(JsonView.class.getName());
        return read(getJavaType(type.getType(), context), input, parameter, view);
    }

    @Override
    protected Object readInternal(Class<?> type, HttpInputMessage input) throws IOException {
        return read(getJavaType(type, null), input, null, null);
    }

    private Object read(JavaType type, HttpInputMessage input, MethodParameter parameter, Class<?> view)
            throws IOException {
        final MediaType media = input.getHeaders().getContentType();
        final JsonMapper mapper = mapperFor(type, media);
        final TokenBuffer tokens = validatedTokens(input, type, parameter, mapper);
        try {
            final var reader = mapper.readerFor(type);
            return (view == null ? reader : reader.withView(view)).readValue(tokens);
        } catch (InvalidDefinitionException exception) {
            throw new HttpMessageConversionException("Type definition error: " + exception.getType(), exception);
        } catch (JacksonException exception) {
            throw new HttpMessageNotReadableException("JSON parse error: " + exception.getOriginalMessage(),
                    exception, input);
        }
    }

    private TokenBuffer validatedTokens(HttpInputMessage input, JavaType type, MethodParameter parameter, JsonMapper mapper)
            throws IOException {
        final Map<List<String>, XssMode> policies = parameter == null ? Map.of() : XssJsonBody.endpointPolicies(parameter);
        final var charset = getCharset(input.getHeaders().getContentType());
        final var stream = StreamUtils.nonClosing(input.getBody());
        try (JsonParser parser = charset.name().startsWith("UTF-")
                ? mapper.createParser(stream) : mapper.createParser(new InputStreamReader(stream, charset))) {
            return jsonBody.readTokens(parser, type, policies);
        } catch (JacksonException exception) {
            throw new XssInputException("body", "请求体必须是合法的 JSON");
        }
    }

    private JsonMapper mapperFor(JavaType type, MediaType media) {
        final var registered = delegate.getMappersForType(type.getRawClass());
        if (media == null || registered.isEmpty()) {
            return delegate.getMapper();
        }
        return registered.entrySet().stream().filter(entry -> entry.getKey().includes(media)).findFirst()
                .map(Map.Entry::getValue).orElseThrow(() -> new IllegalStateException("No ObjectMapper for " + type));
    }
}
