package com.github.zeng.alt.security.abac.server.security;

import com.github.zeng.alt.feign.api.ServiceCallMode;
import com.github.zeng.alt.feign.security.ServiceCallRule;
import com.github.zeng.alt.feign.security.ServiceCallRulesCustomizer;
import com.github.zeng.alt.security.abac.policy.AbacPolicyQueryService;
import io.vavr.control.Option;
import java.util.Set;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpMethod;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

/**
 * 策略查询的服务权限及租户范围；公共组件负责身份认证和上下文生命周期。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class AbacServiceSecurityAutoConfiguration {
    @Bean
    public ServiceCallRulesCustomizer abacServiceRules() {
        return rules -> rules.add(new ServiceCallRule(PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.GET, AbacPolicyQueryService.PATH), ServiceCallMode.SERVICE, "abac:read",
                (client, request) -> Option.of(request.getParameter("tenant")).filter(tenant -> !tenant.isBlank())
                        .exists(tenant -> tenant.equals(request.getHeader(AbacPolicyQueryService.TENANT_HEADER))
                                && client.resources().getOrDefault("tenants", Set.of()).contains(tenant)),
                request -> Option.of(request.getParameter("tenant"))));
    }
}
