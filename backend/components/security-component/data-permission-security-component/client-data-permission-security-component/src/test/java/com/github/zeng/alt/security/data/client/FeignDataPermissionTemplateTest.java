package com.github.zeng.alt.security.data.client;

import com.github.zeng.alt.api.rest.RestResponse;
import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.security.data.model.DataPermissionQuery;
import com.github.zeng.alt.security.data.remote.dto.DataPermissionQueryDto;
import com.github.zeng.alt.security.data.remote.dto.DataPermissionScopeDto;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 客户端接受约束到当前用户的有效范围，远端异常时拒绝查询。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class FeignDataPermissionTemplateTest {
    private final DataPermissionFeignClient client = mock(DataPermissionFeignClient.class);
    private final FeignDataPermissionTemplate template = new FeignDataPermissionTemplate(client);
    private final DataPermissionQueryDto query = new DataPermissionQueryDto("tenant", "resource", "resource");

    @BeforeEach
    void authenticate() {
        final var user = SecurityUser.withUsername("reader").id("7").tenant("tenant").password("unused").build();
        TenantContextHolder.setTenantId("tenant");
        UserContextHolder.setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities()));
    }

    @AfterEach
    void clearContext() {
        TenantContextHolder.clear();
        UserContextHolder.clear();
    }

    @Test
    void returnsTheMatchingScope() {
        final var scope = new DataPermissionQuery("tenant", "7", false, false, Set.of(12L));
        when(client.resolve("tenant", "resource", "resource"))
                .thenReturn(RestResponse.success(new DataPermissionScopeDto(query, scope)));
        assertThat(template.resource("resource").get().get()).isEqualTo(scope);
    }

    @Test
    void rejectsFailedResponsesEvenWhenTheyContainAMatchingScope() {
        final var scope = new DataPermissionQuery("tenant", "7", true, false, Set.of());
        final var response = RestResponse.<DataPermissionScopeDto>fail("拒绝授权")
                .data(new DataPermissionScopeDto(query, scope));
        when(client.resolve("tenant", "resource", "resource")).thenReturn(response);
        assertThat(template.resource("resource").get().isLeft()).isTrue();
    }

    @Test
    void rejectsAScopeForAnotherUser() {
        final var scope = new DataPermissionQuery("tenant", "8", true, false, Set.of());
        when(client.resolve("tenant", "resource", "resource"))
                .thenReturn(RestResponse.success(new DataPermissionScopeDto(query, scope)));
        assertThat(template.resource("resource").get().isLeft()).isTrue();
    }

    @Test
    void deniesOnRemoteError() {
        when(client.resolve("tenant", "resource", "resource")).thenThrow(new IllegalStateException("unavailable"));
        assertThat(template.resource("resource").get().isLeft()).isTrue();
    }

    @Test
    void rejectsBeforeCallingTheServerWithoutAUser() {
        UserContextHolder.clear();
        assertThat(template.resource("resource").get().isLeft()).isTrue();
        verifyNoInteractions(client);
    }
}
