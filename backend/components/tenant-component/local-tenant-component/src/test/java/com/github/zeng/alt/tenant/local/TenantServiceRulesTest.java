package com.github.zeng.alt.tenant.local;

import com.github.zeng.alt.feign.api.ServiceCallMode;
import com.github.zeng.alt.feign.security.ServiceCallRules;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 租户元数据与运行连接只允许匹配的 SERVICE 请求。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class TenantServiceRulesTest {
    @Test
    void serviceModeOnlyGrantsExactGetEndpoints() {
        final var rules = new ServiceCallRules();
        new LocalTenantStoreSecurityAutoConfiguration().tenantServiceRules(new TenantStoreProperties()).customize(rules);
        assertThat(allowed(rules, "GET", "/v1/tenants")).isTrue();
        assertThat(allowed(rules, "GET", "/v1/tenants/master")).isTrue();
        assertThat(allowed(rules, "GET", "/v1/tenants/connections/runtime")).isTrue();
        assertThat(allowed(rules, "POST", "/v1/tenants/master")).isFalse();
        assertThat(allowed(rules, "GET", "/v1/tenants-evil")).isFalse();
        assertThat(rules.build()).allSatisfy(rule -> assertThat(rule.allows(ServiceCallMode.USER)).isFalse());
    }

    private boolean allowed(ServiceCallRules rules, String method, String path) {
        final var request = new MockHttpServletRequest(method, path);
        request.setServletPath(path);
        return rules.build().stream().filter(rule -> rule.matcher().matches(request)).findFirst()
                .map(rule -> rule.allows(ServiceCallMode.SERVICE)).orElse(false);
    }
}
