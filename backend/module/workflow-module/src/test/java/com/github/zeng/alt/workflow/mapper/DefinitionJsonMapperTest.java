package com.github.zeng.alt.workflow.mapper;

import com.github.zeng.alt.api.exception.BaseException;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 新草稿可以没有定义，损坏的定义不能被当成空白草稿。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class DefinitionJsonMapperTest {
    private final DefinitionJsonMapper mapper = new DefinitionJsonMapper(JsonMapper.builder().build());

    @Test
    void distinguishesMissingAndCorruptDefinitions() {
        assertThat(mapper.parse(null)).isNull();
        assertThat(mapper.parse("{\"name\":\"expense\"}").get("name").asString()).isEqualTo("expense");
        assertThatThrownBy(() -> mapper.parse("{")).isInstanceOf(BaseException.class);
        assertThatThrownBy(() -> mapper.parse("null")).isInstanceOf(BaseException.class);
    }
}
