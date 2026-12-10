package com.github.zeng.alt.security.xss;

import org.owasp.html.PolicyFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import tools.jackson.databind.ObjectMapper;

/**
 * 装配两种 Web 栈共用的 XSS 策略。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@AutoConfiguration
@ConditionalOnWebApplication
@EnableConfigurationProperties(XssProperties.class)
@Import({XssHtmlPolicyConfiguration.class, XssProblemAdvice.class})
public class XssWebAutoConfiguration {
    @Bean
    @ConditionalOnMissingBean
    XssTemplate xssTemplate(XssProperties properties, PolicyFactory htmlPolicy) {
        return new XssTemplate(properties, htmlPolicy);
    }

    @Bean
    XssJsonBody xssJsonBody(ObjectMapper mapper, XssTemplate template) {
        return new XssJsonBody(mapper, template);
    }
}
