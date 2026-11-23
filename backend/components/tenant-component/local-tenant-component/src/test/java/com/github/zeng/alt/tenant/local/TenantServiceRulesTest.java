package com.github.zeng.alt.tenant.local;

import com.github.zeng.alt.feign.api.ServiceCallMode;
import com.github.zeng.alt.feign.api.ServiceCallProperties;
import com.github.zeng.alt.feign.security.ServiceCallRules;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 租户元数据与运行连接的独立服务权限。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class TenantServiceRulesTest {
    @Test
    void metadataAndConnectionPrivilegesAreSeparateAndOnlyGrantExactGetEndpoints() {
        final var rules = new ServiceCallRules();
        new LocalTenantStoreSecurityAutoConfiguration().tenantServiceRules(new TenantStoreProperties()).customize(rules);
        var client = new com.github.zeng.alt.feign.api.ServiceCredentialDto("workflow", "62af8704764faf8ea82fc61ce9c4c3908b6cb97d463a634e9e587d7c885db0ef", true, Set.of("tenant:read"), java.util.Map.of());
        assertThat(allowed(rules, client, "GET", "/v1/tenants")).isTrue();
        assertThat(allowed(rules, client, "GET", "/v1/tenants/master")).isTrue();
        assertThat(allowed(rules, client, "POST", "/v1/tenants/master")).isFalse();
        assertThat(allowed(rules, client, "GET", "/v1/tenants-evil")).isFalse();
        assertThat(allowed(rules, client, "GET", "/v1/tenants/connections/runtime")).isFalse();
        client = new com.github.zeng.alt.feign.api.ServiceCredentialDto("workflow", "62af8704764faf8ea82fc61ce9c4c3908b6cb97d463a634e9e587d7c885db0ef", true, Set.of("tenant:connections"), java.util.Map.of());
        assertThat(allowed(rules, client, "GET", "/v1/tenants/connections/runtime")).isTrue();
        assertThat(allowed(rules, client, "GET", "/v1/tenants/master")).isFalse();
    }

    private boolean allowed(ServiceCallRules rules, com.github.zeng.alt.feign.api.ServiceCredentialDto client, String method, String path) {
        final var request = new MockHttpServletRequest(method, path); request.setServletPath(path);
        return rules.build().stream().filter(rule -> rule.matcher().matches(request)).findFirst()
                .map(rule -> rule.allows(client, request, ServiceCallMode.SERVICE)).orElse(false);
    }
}
