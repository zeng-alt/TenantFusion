package com.github.zeng.alt.workflow.mapper;

import com.github.zeng.alt.api.exception.BaseException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

/**
 * FormDefinition JSON 字符串 → JsonNode 的转换器。
 * <p>
 * 供 MapStruct（FormTemplateVersionMapper）通过 {@code uses} 注入调用；
 * 版本列表不读取定义，详情中损坏的定义不能当作空白初稿。
 *
 * @author zengAlt
 */
@Component
public class DefinitionJsonMapper {

    private final ObjectMapper objectMapper;

    public DefinitionJsonMapper(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * 解析表单定义 JSON 字符串
     *
     * @param definition 定义 JSON 字符串
     * @return 定义对象，尚未填写的草稿沿用原有空值约定
     * @throws BaseException 已保存的定义无法解析时抛出
     */
    public JsonNode parse(String definition) {
        if (definition == null || definition.isBlank()) {
            return null;
        }
        try {
            final JsonNode parsed = objectMapper.readTree(definition);
            if (!parsed.isObject()) {
                throw new BaseException("表单定义必须是 JSON 对象");
            }
            return parsed;
        } catch (JacksonException e) {
            throw new BaseException("表单定义解析失败，请检查已保存的版本", e);
        }
    }
}
