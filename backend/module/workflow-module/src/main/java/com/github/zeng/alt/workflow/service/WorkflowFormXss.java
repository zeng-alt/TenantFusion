package com.github.zeng.alt.workflow.service;

import com.github.zeng.alt.form.schema.DslNode;
import com.github.zeng.alt.form.schema.DslParser;
import com.github.zeng.alt.security.xss.XssMode;
import com.github.zeng.alt.security.xss.XssTemplate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;

import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 按 Workflow 服务端表单定义识别富文本字段。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Component
@RequiredArgsConstructor
public class WorkflowFormXss {
    private final DslParser parser;
    private final XssTemplate template;

    /** 读取 FormKit 定义中的富文本字段。 */
    public Set<String> richFields(JsonNode definition) {
        return nodes(parser.parse(definition))
                .filter(DslNode::isField)
                .filter(node -> "richText".equals(node.type()))
                .map(DslNode::name)
                .filter(Objects::nonNull)
                .collect(Collectors.toUnmodifiableSet());
    }

    /** 校验动态表单的普通字段并清洗富文本。 */
    public JsonNode readInput(JsonNode data, Set<String> richFields) {
        return transform(data, "", richFields, false);
    }

    /** 清洗回显用的富文本，保留历史普通值。 */
    public JsonNode cleanForDisplay(JsonNode data, Set<String> richFields) {
        return transform(data, "", richFields, true);
    }

    private Stream<DslNode> nodes(DslNode node) {
        return node == null ? Stream.empty() : Stream.concat(Stream.of(node), node.children().stream().flatMap(this::nodes));
    }

    private JsonNode transform(JsonNode data, String field, Set<String> richFields, boolean display) {
        if (data == null) {
            return JsonNodeFactory.instance.nullNode();
        }
        if (data instanceof ObjectNode object) {
            final ObjectNode copy = JsonNodeFactory.instance.objectNode();
            final Set<String> fields = field.isEmpty() ? richFields : Set.of();
            object.properties().forEach(entry -> {
                final String path = field.isEmpty() ? entry.getKey() : field + "." + entry.getKey();
                copy.set(entry.getKey(), transform(entry.getValue(), path, fields, display));
            });
            return copy;
        }
        if (data instanceof ArrayNode array) {
            final ArrayNode copy = JsonNodeFactory.instance.arrayNode();
            array.forEach(value -> copy.add(transform(value, field, richFields, display)));
            return copy;
        }
        if (!data.isTextual()) {
            return data;
        }
        final String text = data.asString();
        final boolean rich = richFields.contains(field);
        if (display) {
            return rich ? JsonNodeFactory.instance.stringNode(template.sanitizeHtml(text)) : data;
        }
        final XssMode mode = rich ? XssMode.RICH_TEXT : XssMode.PLAIN_TEXT;
        return JsonNodeFactory.instance.stringNode(template.apply(text, mode, field));
    }
}
