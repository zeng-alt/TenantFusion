package com.github.zeng.alt.security.abac.server.security;

import com.github.zeng.alt.feign.api.ServiceCallMode;
import com.github.zeng.alt.feign.api.ServiceCallProperties;
import com.github.zeng.alt.feign.security.ServiceCallRules;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockHttpServletRequest;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 策略查询的服务权限、租户范围与租户头一致性。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class AbacServiceRulesTest {
    @ParameterizedTest
    @CsvSource({"t001,t001,true", "t001,t002,false", "t002,t002,false", "'',t001,false"})
    void policyReadRequiresScopeAllowedTenantAndMatchingTenantHeader(String header, String tenant, boolean allowed) {
        final var rules = new ServiceCallRules(); new AbacServiceSecurityAutoConfiguration().abacServiceRules().customize(rules);
        var client = new com.github.zeng.alt.feign.api.ServiceCredentialDto("workflow", "62af8704764faf8ea82fc61ce9c4c3908b6cb97d463a634e9e587d7c885db0ef", true, Set.of("abac:read"), Map.of("tenants", Set.of("t001")));
        final var request = new MockHttpServletRequest("GET", "/internal/abac/policies");
        request.setServletPath("/internal/abac/policies"); request.addHeader("X-Tenant-Id", header); request.setParameter("tenant", tenant);
        final var rule = rules.build().getFirst();
        assertThat(rule.allows(client, request, ServiceCallMode.SERVICE)).isEqualTo(allowed);
        assertThat(rule.allows(client, request, ServiceCallMode.USER)).isFalse();
        client = new com.github.zeng.alt.feign.api.ServiceCredentialDto("workflow", "62af8704764faf8ea82fc61ce9c4c3908b6cb97d463a634e9e587d7c885db0ef", true, java.util.Set.of(), java.util.Map.of()); assertThat(rule.allows(client, request, ServiceCallMode.SERVICE)).isFalse();
    }
}
