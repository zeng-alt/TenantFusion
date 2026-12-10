package com.github.zeng.alt.security.xss;

import org.junit.jupiter.api.Test;
import org.owasp.html.HtmlPolicyBuilder;
import org.owasp.html.PolicyFactory;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证默认富文本策略的 Spring 装配和宿主自定义策略。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class XssPolicyFactoryTest {
    private final WebApplicationContextRunner context = new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(XssWebAutoConfiguration.class))
            .withBean(ObjectMapper.class, () -> JsonMapper.builder().build());

    @Test
    void registersDefaultPolicyFactory() {
        context.run(application -> {
            assertThat(application).hasSingleBean(PolicyFactory.class);
            assertThat(application.getBean("xssHtmlPolicyFactory", PolicyFactory.class)
                    .sanitize("<p class='note'>正文</p>")).isEqualTo("<p>正文</p>");
        });
    }

    @Test
    void usesHostPolicyFactoryForRichText() {
        context.withBean(PolicyFactory.class, () -> new HtmlPolicyBuilder().allowElements("mark").toFactory())
                .run(application -> {
                    assertThat(application).hasSingleBean(PolicyFactory.class);
                    final XssTemplate template = application.getBean(XssTemplate.class);
                    assertThat(template.apply("<mark>重点</mark>", XssMode.RICH_TEXT, "content"))
                            .isEqualTo("<mark>重点</mark>");
                    assertThat(template.sanitizeHtml("<mark>旧记录</mark>")).isEqualTo("<mark>旧记录</mark>");
                });
    }
}
