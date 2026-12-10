package com.github.zeng.alt.security.xss.web;

import com.github.zeng.alt.security.xss.XssJsonBody;
import com.github.zeng.alt.security.xss.XssMode;
import com.github.zeng.alt.security.xss.XssProperties;
import com.github.zeng.alt.security.xss.XssTemplate;
import org.springframework.core.MethodParameter;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.http.converter.SmartHttpMessageConverter;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.RequestBodyAdviceAdapter;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Type;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * 校验 MVC 文本请求体，并传递 JSON 请求参数的注解信息。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
class XssBodyAdvice extends RequestBodyAdviceAdapter {
    static final String PARAMETER_HINT = XssBodyAdvice.class.getName() + ".parameter";

    private final XssProperties properties;
    private final XssTemplate template;

    XssBodyAdvice(XssProperties properties, XssTemplate template) {
        this.properties = properties;
        this.template = template;
    }

    @Override
    public boolean supports(MethodParameter parameter, Type type, Class<? extends HttpMessageConverter<?>> converter) {
        return properties.enabled() && (XssMvcJsonConverter.class.isAssignableFrom(converter)
                || StringHttpMessageConverter.class.isAssignableFrom(converter));
    }

    @Override
    public HttpInputMessage beforeBodyRead(
            HttpInputMessage input,
            MethodParameter parameter,
            Type type,
            Class<? extends HttpMessageConverter<?>> converter
    ) throws IOException {
        return StringHttpMessageConverter.class.isAssignableFrom(converter)
                ? readText(input, parameter, input.getHeaders().getContentType()) : input;
    }

    @Override
    public Map<String, Object> determineReadHints(
            MethodParameter parameter, Type type, Class<? extends SmartHttpMessageConverter<?>> converter
    ) {
        return Map.of(PARAMETER_HINT, parameter);
    }

    private HttpInputMessage readText(HttpInputMessage input, MethodParameter parameter, MediaType media) throws IOException {
        final XssMode mode = XssJsonBody.textPolicy(parameter);
        if (mode == XssMode.STRUCTURED) {
            return input;
        }
        final byte[] bytes = input.getBody().readAllBytes();
        final String value = new String(bytes, charset(media));
        final String sanitized = template.apply(value, mode, "body");
        return sanitized.equals(value)
                ? new BodyInputMessage(input.getHeaders(), bytes)
                : replace(input, media, sanitized.getBytes(StandardCharsets.UTF_8));
    }

    private Charset charset(MediaType media) {
        return media != null && media.getCharset() != null ? media.getCharset() : StandardCharsets.UTF_8;
    }

    private HttpInputMessage replace(HttpInputMessage input, MediaType media, byte[] bytes) {
        final var headers = new HttpHeaders();
        headers.putAll(input.getHeaders());
        headers.setContentType(media == null ? new MediaType(MediaType.TEXT_PLAIN, StandardCharsets.UTF_8)
                : new MediaType(media, StandardCharsets.UTF_8));
        headers.setContentLength(bytes.length);
        return new BodyInputMessage(headers, bytes);
    }

    private record BodyInputMessage(HttpHeaders headers, byte[] bytes) implements HttpInputMessage {
        @Override
        public InputStream getBody() {
            return new ByteArrayInputStream(bytes);
        }

        @Override
        public HttpHeaders getHeaders() {
            return headers;
        }
    }
}
