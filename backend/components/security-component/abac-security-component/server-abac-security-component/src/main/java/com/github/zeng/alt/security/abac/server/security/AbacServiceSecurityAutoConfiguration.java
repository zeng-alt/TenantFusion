package com.github.zeng.alt.security.abac.server.security;

import com.github.zeng.alt.feign.api.ServiceCallMode;
import com.github.zeng.alt.feign.security.ServiceCallRule;
import com.github.zeng.alt.feign.security.ServiceCallRulesCustomizer;
import com.github.zeng.alt.security.abac.policy.AbacPolicyQueryService;
import io.vavr.control.Option;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpMethod;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

/**
 * 策略查询的 SERVICE 模式与数据租户上下文，公共组件负责共享凭据认证。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class AbacServiceSecurityAutoConfiguration {
    @Bean
    public ServiceCallRulesCustomizer abacServiceRules() {
        return rules -> rules.add(new ServiceCallRule(PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.GET, AbacPolicyQueryService.PATH), ServiceCallMode.SERVICE,
                request -> Option.of(request.getParameter("tenant"))));
    }
}
