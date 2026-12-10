package com.github.zeng.alt.security.xss;

import org.owasp.html.HtmlSanitizer;
import org.owasp.html.PolicyFactory;

import java.util.List;

/**
 * 公用文本校验与富文本清洗，业务层可用于根据表单定义处理动态字段。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
public final class XssTemplate {
    private final XssProperties properties;
    private final PolicyFactory htmlPolicy;

    public XssTemplate(XssProperties properties, PolicyFactory htmlPolicy) {
        this.properties = properties;
        this.htmlPolicy = htmlPolicy;
    }

    /**
     * 按字段策略处理输入。
     *
     * @param value 请求中的字符串
     * @param mode 字段策略
     * @param field 面向调用方的字段路径
     * @return 策略处理后的字符串
     */
    public String apply(String value, XssMode mode, String field) {
        return apply(value, mode, (CharSequence) field);
    }

    String apply(String value, XssMode mode, CharSequence field) {
        if (!properties.enabled() || mode == XssMode.STRUCTURED) {
            return value;
        }
        if (mode == XssMode.RICH_TEXT) {
            return sanitizeHtml(value);
        }
        if (value.indexOf('<') >= 0) {
            final var policy = new PlainTextPolicy(field);
            // 纯文本校验读取原始标签事件，包含未配对的结束标签。
            HtmlSanitizer.sanitize(value, policy, balanced -> policy);
        }
        return value;
    }

    /** 使用同一白名单清洗即将渲染的富文本，包括已保存的数据。 */
    public String sanitizeHtml(String html) {
        return htmlPolicy.sanitize(html);
    }

    private record PlainTextPolicy(CharSequence field) implements HtmlSanitizer.Policy {
        @Override
        public void openTag(String elementName, List<String> attrs) {
            reject();
        }

        @Override
        public void closeTag(String elementName) {
            reject();
        }

        private void reject() {
            throw new XssInputException(field.toString(), "此字段只接受纯文本");
        }

        @Override
        public void openDocument() {
        }

        @Override
        public void closeDocument() {
        }

        @Override
        public void text(String text) {
        }
    }
}
