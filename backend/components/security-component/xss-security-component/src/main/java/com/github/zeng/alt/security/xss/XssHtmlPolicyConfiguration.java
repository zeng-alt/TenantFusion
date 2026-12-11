package com.github.zeng.alt.security.xss;

import org.owasp.html.HtmlPolicyBuilder;
import org.owasp.html.PolicyFactory;
import org.springframework.aot.hint.MemberCategory;
import org.springframework.aot.hint.annotation.RegisterReflection;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.regex.Pattern;

/**
 * 装配请求处理与历史富文本回显共用的默认 HTML 策略。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@Configuration(proxyBeanMethods = false)
@RegisterReflection(
        classNames = {"org.owasp.shim.ForJava10AndLater", "org.owasp.shim.ForJava8"},
        memberCategories = MemberCategory.INVOKE_DECLARED_CONSTRUCTORS
)
public class XssHtmlPolicyConfiguration {
    private static final Pattern HTTPS = Pattern.compile("https://[^\\s]+", Pattern.CASE_INSENSITIVE);

    /** 提供默认的富文本标签与链接白名单。 */
    @Bean
    @ConditionalOnMissingBean(PolicyFactory.class)
    public PolicyFactory xssHtmlPolicyFactory() {
        return new HtmlPolicyBuilder()
                .allowElements("p", "br", "strong", "b", "em", "i", "ul", "ol", "li", "a")
                .allowUrlProtocols("https")
                .allowAttributes("href").matching(HTTPS).onElements("a")
                .requireRelNofollowOnLinks()
                .toFactory();
    }
}
