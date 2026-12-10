package com.github.zeng.alt.security.abac.server.security;

import com.github.zeng.alt.feign.api.ServiceCallMode;
import com.github.zeng.alt.feign.security.ServiceCallRules;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 策略查询的 SERVICE 模式与数据租户上下文。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class AbacServiceRulesTest {
    @ParameterizedTest
    @ValueSource(strings = {"t001", "t002"})
    void policyReadRequiresServiceModeAndUsesTheQueryTenant(String tenant) {
        final var rules = new ServiceCallRules();
        new AbacServiceSecurityAutoConfiguration().abacServiceRules().customize(rules);
        final var request = new MockHttpServletRequest("GET", "/internal/abac/policies");
        request.setServletPath("/internal/abac/policies");
        request.setParameter("tenant", tenant);
        final var rule = rules.build().getFirst();
        assertThat(rule.matcher().matches(request)).isTrue();
        assertThat(rule.allows(ServiceCallMode.SERVICE)).isTrue();
        assertThat(rule.allows(ServiceCallMode.USER)).isFalse();
        assertThat(rule.tenant().apply(request).get()).isEqualTo(tenant);
    }
}
