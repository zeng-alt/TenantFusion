package com.github.zeng.alt.security.xss;

import org.springframework.core.MethodParameter;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.util.TokenBuffer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 在 Jackson 绑定请求对象之前，逐 token 应用 JSON 字段策略。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public final class XssJsonBody {
    private final ObjectMapper mapper;
    private final XssTemplate template;
    private final JavaType unknownType;
    private final Map<JavaType, Shape> shapes = new ConcurrentHashMap<>();

    XssJsonBody(ObjectMapper mapper, XssTemplate template) {
        this.mapper = mapper;
        this.template = template;
        this.unknownType = mapper.constructType(Object.class);
    }

    /** 校验输入流，并缓冲校验后的 token 供 MVC 绑定使用。 */
    public TokenBuffer readTokens(JsonParser input, JavaType type, Map<List<String>, XssMode> policies) {
        final TokenBuffer output = TokenBuffer.forGeneration();
        try {
            new Scanner(input, output).scan(type, policies);
            return output;
        } catch (JacksonException exception) {
            throw invalidJson();
        }
    }

    /** 校验 WebFlux 已分帧的 token，只在富文本改变时重建当前帧。 */
    public TokenBuffer validateTokens(TokenBuffer tokens, JavaType type, Map<List<String>, XssMode> policies) {
        try (JsonParser input = tokens.asParser()) {
            final var scanner = new Scanner(input, null);
            scanner.scan(type, policies);
            if (scanner.replacements == null) {
                return tokens;
            }
            return replaceStrings(tokens, scanner.replacements);
        } catch (JacksonException exception) {
            throw invalidJson();
        }
    }

    /** 合并控制器类、方法和请求体参数的策略。 */
    public static Map<List<String>, XssMode> endpointPolicies(MethodParameter parameter) {
        final var policies = new HashMap<List<String>, XssMode>();
        addPolicies(policies, List.of(), parameter.getContainingClass().getAnnotation(XssPolicy.class));
        addPolicies(policies, List.of(), parameter.getMethodAnnotation(XssPolicy.class));
        final XssPolicy declared = parameter.getParameterAnnotation(XssPolicy.class);
        addPolicies(policies, List.of(), declared);
        if (declared != null && declared.fields().length == 0) {
            policies.put(List.of(), declared.value());
        }
        return policies;
    }

    /** 获取整个字符串请求体的策略。 */
    public static XssMode textPolicy(MethodParameter parameter) {
        return endpointPolicies(parameter).getOrDefault(List.of(), XssMode.PLAIN_TEXT);
    }

    private Shape inspect(JavaType type) {
        final XssPolicy typePolicy = type.getRawClass().getAnnotation(XssPolicy.class);
        final JavaType contentType = type.getContentType() == null ? unknownType : type.getContentType();
        if (type.isContainerType() || type.hasRawClass(Object.class) || JsonNode.class.isAssignableFrom(type.getRawClass())) {
            return new Shape(contentType, typePolicy, Map.of());
        }
        final var propertiesByName = new HashMap<String, Property>();
        final var introspector = mapper.deserializationConfig().classIntrospectorInstance();
        final var properties = introspector.introspectForDeserialization(type, introspector.introspectClassAnnotations(type))
                .findProperties();
        properties.stream().filter(property -> property.getPrimaryMember() != null).forEach(property -> {
            final var metadata = new Property(property.getName(), property.getPrimaryType(),
                    property.getPrimaryMember().getAnnotation(XssPolicy.class));
            propertiesByName.put(metadata.name(), metadata);
            property.findAliases().forEach(alias -> propertiesByName.putIfAbsent(alias.getSimpleName(), metadata));
        });
        return new Shape(contentType, typePolicy, Map.copyOf(propertiesByName));
    }

    private static void addPolicies(Map<List<String>, XssMode> policies, List<String> prefix, XssPolicy annotation) {
        if (annotation == null) {
            return;
        }
        for (String field : annotation.fields()) {
            if (!field.isBlank()) {
                final var path = new ArrayList<>(prefix);
                path.addAll(List.of(field.split("\\.")));
                policies.put(List.copyOf(path), annotation.value());
            }
        }
    }

    private static TokenBuffer replaceStrings(TokenBuffer tokens, Map<Integer, String> replacements) {
        final TokenBuffer output = TokenBuffer.forGeneration();
        try (JsonParser input = tokens.asParser()) {
            for (int index = 0; input.nextToken() != null; index++) {
                final String replacement = replacements.get(index);
                if (replacement == null) {
                    output.copyCurrentEvent(input);
                    continue;
                }
                output.writeString(replacement);
            }
        }
        return output;
    }

    private static XssInputException invalidJson() {
        return new XssInputException("body", "请求体必须是合法的 JSON");
    }

    private record Shape(JavaType contentType, XssPolicy annotation, Map<String, Property> properties) {
    }

    private record Property(String name, JavaType type, XssPolicy annotation) {
    }

    private final class Scanner {
        private final JsonParser input;
        private final TokenBuffer output;
        private final List<String> path = new ArrayList<>();
        private final StringBuilder displayPath = new StringBuilder();
        private Map<Integer, String> replacements;
        private int index;

        private Scanner(JsonParser input, TokenBuffer output) {
            this.input = input;
            this.output = output;
        }

        private void scan(JavaType type, Map<List<String>, XssMode> policies) {
            if (input.nextToken() == null) {
                return;
            }
            scanValue(type, policies, null, false);
            if (input.nextToken() != null) {
                throw invalidJson();
            }
        }

        private void scanValue(
                JavaType type, Map<List<String>, XssMode> policies, XssPolicy annotation, boolean structured
        ) {
            final XssMode mode = structured ? XssMode.STRUCTURED : mode(policies, annotation);
            switch (input.currentToken()) {
                case START_OBJECT -> scanObject(type, policies, annotation, mode == XssMode.STRUCTURED);
                case START_ARRAY -> scanArray(type, policies, annotation, mode == XssMode.STRUCTURED);
                case VALUE_STRING -> scanString(mode);
                case VALUE_NUMBER_INT, VALUE_NUMBER_FLOAT, VALUE_TRUE, VALUE_FALSE, VALUE_NULL -> copyToken();
                default -> throw invalidJson();
            }
        }

        private XssMode mode(Map<List<String>, XssMode> policies, XssPolicy annotation) {
            if (annotation != null && annotation.fields().length == 0) {
                return annotation.value();
            }
            return policies.getOrDefault(path, XssMode.PLAIN_TEXT);
        }

        private void scanObject(
                JavaType type, Map<List<String>, XssMode> policies, XssPolicy annotation, boolean structured
        ) {
            final Shape shape = structured ? null : shapes.computeIfAbsent(type, XssJsonBody.this::inspect);
            final var activePolicies = structured ? policies : scopedPolicies(policies, shape.annotation(), annotation);
            final var names = new HashSet<String>();
            copyToken();
            while (input.nextToken() == JsonToken.PROPERTY_NAME) {
                final String name = input.currentName();
                if (!names.add(name)) {
                    throw invalidJson();
                }
                copyToken();
                if (input.nextToken() == null) {
                    throw invalidJson();
                }
                if (structured) {
                    scanValue(unknownType, activePolicies, null, true);
                    continue;
                }
                scanProperty(name, shape, activePolicies);
            }
            end(JsonToken.END_OBJECT);
        }

        private void scanProperty(String name, Shape shape, Map<List<String>, XssMode> policies) {
            final Property property = shape.properties().get(name);
            final int length = displayPath.length();
            if (length != 0) {
                displayPath.append('.');
            }
            displayPath.append(name);
            path.add(property == null ? name : property.name());
            scanValue(property == null ? shape.contentType() : property.type(), policies,
                    property == null ? null : property.annotation(), false);
            path.removeLast();
            displayPath.setLength(length);
        }

        private Map<List<String>, XssMode> scopedPolicies(
                Map<List<String>, XssMode> policies, XssPolicy type, XssPolicy field
        ) {
            if (type == null && (field == null || field.fields().length == 0)) {
                return policies;
            }
            final var scoped = new HashMap<List<String>, XssMode>();
            addPolicies(scoped, path, type);
            scoped.putAll(policies);
            addPolicies(scoped, path, field);
            return scoped;
        }

        private void scanArray(
                JavaType type, Map<List<String>, XssMode> policies, XssPolicy annotation, boolean structured
        ) {
            final JavaType content = !structured && type.getContentType() != null ? type.getContentType() : unknownType;
            final int length = displayPath.length();
            copyToken();
            for (int position = 0; input.nextToken() != JsonToken.END_ARRAY; position++) {
                if (input.currentToken() == null) {
                    throw invalidJson();
                }
                if (!structured) {
                    displayPath.append('[').append(position).append(']');
                }
                scanValue(content, policies, annotation, structured);
                displayPath.setLength(length);
            }
            end(JsonToken.END_ARRAY);
        }

        private void scanString(XssMode mode) {
            if (mode == XssMode.STRUCTURED) {
                copyToken();
                return;
            }
            final String text = input.getString();
            final String sanitized = template.apply(text, mode, displayPath.isEmpty() ? "body" : displayPath);
            if (output != null) {
                output.writeString(sanitized);
            } else if (!text.equals(sanitized)) {
                if (replacements == null) {
                    replacements = new HashMap<>();
                }
                replacements.put(index, sanitized);
            }
            index++;
        }

        private void end(JsonToken expected) {
            if (input.currentToken() != expected) {
                throw invalidJson();
            }
            copyToken();
        }

        private void copyToken() {
            if (output != null) {
                output.copyCurrentEvent(input);
            }
            index++;
        }
    }
}
