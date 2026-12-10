package com.github.zeng.alt.workflow.service;

import com.github.zeng.alt.form.schema.DslParser;
import com.github.zeng.alt.security.xss.XssHtmlPolicyConfiguration;
import com.github.zeng.alt.security.xss.XssInputException;
import com.github.zeng.alt.security.xss.XssProperties;
import com.github.zeng.alt.security.xss.XssTemplate;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 动态表单只依据服务端定义识别富文本。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class WorkflowFormXssTest {
    private final JsonMapper mapper = JsonMapper.builder().build();
    private final WorkflowFormXss xss = new WorkflowFormXss(new DslParser(),
            new XssTemplate(new XssProperties(true), new XssHtmlPolicyConfiguration().xssHtmlPolicyFactory()));
    private final Set<String> richFields = xss.richFields(mapper.readTree("""
            {"root":{"category":"container","children":[
              {"category":"field","type":"richText","name":"notes"},
              {"category":"field","type":"text","name":"title"}]}}
            """));

    @Test
    void sanitizesDeclaredRichFieldsAndKeepsOrdinaryValues() {
        final var input = mapper.readTree("""
                {"notes":"<p class='note'>正文</p>","title":"A & B","values":[1,{"text":"1 < 2"}]}
                """);
        final var result = xss.readInput(input, richFields);

        assertThat(result.path("notes").asString()).isEqualTo("<p>正文</p>");
        assertThat(result.path("title").asString()).isEqualTo("A & B");
        assertThat(result.path("values")).isEqualTo(input.path("values"));
        assertThat(input.path("notes").asString()).contains("class=");
    }

    @Test
    void unknownFieldsKeepThePlainTextPolicy() {
        final var input = mapper.readTree("""
                {"fieldType":"richText","extra":{"notes":"<p>只是普通字段</p>"}}
                """);

        assertThatThrownBy(() -> xss.readInput(input, richFields))
                .isInstanceOfSatisfying(XssInputException.class, exception ->
                        assertThat(exception.getBody().getProperties()).containsEntry("field", "extra.notes"));
    }

    @Test
    void cleansPreviouslyStoredRichTextWhenReadingDetails() {
        final var stored = mapper.readTree("""
                {"notes":"<p class='old'>旧记录</p>","title":"字面文本 <p>"}
                """);
        final var result = xss.cleanForDisplay(stored, richFields);

        assertThat(result.path("notes").asString()).isEqualTo("<p>旧记录</p>");
        assertThat(result.path("title")).isEqualTo(stored.path("title"));
    }
}
