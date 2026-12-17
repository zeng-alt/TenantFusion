package com.github.zeng.alt.security.abac.client.remote;

import com.github.zeng.alt.api.rest.RestResponse;
import com.github.zeng.alt.security.abac.client.config.AbacClientProperties;
import com.github.zeng.alt.security.abac.policy.AbacPolicyQuery;
import com.github.zeng.alt.security.abac.policy.AbacPolicyQueryService;
import com.github.zeng.alt.security.abac.policy.AbacPolicySnapshotDto;
import feign.RequestTemplate;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Feign 适配及客户端独立身份配置，不读用户请求或用户 Token。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class FeignAbacPolicyQueryServiceTest {
    private final AbacPolicyFeignClient client = mock(AbacPolicyFeignClient.class);
    private final FeignAbacPolicyQueryService source = new FeignAbacPolicyQueryService(client);
    private final AbacPolicyQuery query = new AbacPolicyQuery("t001", "update");

    @Test
    void readsPolicySnapshotUsingTheQueryTenantForBothProtocolAndHeader() {
        final var snapshot = new AbacPolicySnapshotDto("t001", "update", "v1", List.of());
        when(client.get("t001", "update", "t001")).thenReturn(RestResponse.success(snapshot));
        assertThat(source.get(query).get()).isSameAs(snapshot);
        verify(client).get("t001", "update", "t001");
    }

    @Test
    void ignoresPolicyDataWhenTheResponseIsUnsuccessful() {
        final var snapshot = new AbacPolicySnapshotDto("t001", "update", "v1", List.of());
        when(client.get("t001", "update", "t001"))
                .thenReturn(RestResponse.<AbacPolicySnapshotDto>fail("策略读取失败").data(snapshot));
        assertThat(source.get(query).isLeft()).isTrue();
    }

    @Test
    void emptyOrFailedFeignResponsesAreNotEmptyRuleSets() {
        assertThat(source.get(query).getLeft().code()).isEqualTo("POLICY_REMOTE_EMPTY");
        when(client.get("t001", "update", "t001")).thenThrow(new IllegalStateException("unavailable"));
        assertThat(source.get(query).getLeft().code()).isEqualTo("POLICY_REMOTE_FAILED");
    }

    @Test
    void feignConfigurationIsIsolatedAndRequiresServiceCredentials() {
        final var configuration = new AbacFeignConfiguration();
        assertThat(configuration.abacFeignClientConfigurer().inheritParentConfiguration()).isFalse();
        assertThat(configuration.abacRequestOptions(properties()).connectTimeoutMillis()).isEqualTo(3000);
        assertThat(configuration.abacRequestOptions(properties()).readTimeoutMillis()).isEqualTo(5000);
        assertThat(configuration.abacRequestOptions(properties()).isFollowRedirects()).isFalse();

    }

    private AbacClientProperties properties() {
        final var properties = new AbacClientProperties();
        return properties;
    }
}
