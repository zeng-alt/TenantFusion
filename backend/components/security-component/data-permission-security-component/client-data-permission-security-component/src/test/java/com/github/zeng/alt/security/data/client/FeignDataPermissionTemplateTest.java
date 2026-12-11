package com.github.zeng.alt.security.data.client;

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
    private final DataPermissionQueryDto query = new DataPermissionQueryDto("tenant", "resource", "item:list");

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
        when(client.resolve("tenant", "resource", "item:list")).thenReturn(new DataPermissionScopeDto(query, scope));
        assertThat(template.resource("resource").permission("item:list").get().get()).isEqualTo(scope);
    }

    @Test
    void rejectsAScopeForAnotherUser() {
        final var scope = new DataPermissionQuery("tenant", "8", true, false, Set.of());
        when(client.resolve("tenant", "resource", "item:list")).thenReturn(new DataPermissionScopeDto(query, scope));
        assertThat(template.resource("resource").permission("item:list").get().isLeft()).isTrue();
    }

    @Test
    void deniesOnRemoteError() {
        when(client.resolve("tenant", "resource", "item:list")).thenThrow(new IllegalStateException("unavailable"));
        assertThat(template.resource("resource").permission("item:list").get().isLeft()).isTrue();
    }

    @Test
    void rejectsBeforeCallingTheServerWithoutAUser() {
        UserContextHolder.clear();
        assertThat(template.resource("resource").permission("item:list").get().isLeft()).isTrue();
        verifyNoInteractions(client);
    }
}
