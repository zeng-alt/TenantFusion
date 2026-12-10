package com.github.zeng.alt.admin.infrastructure.security;

import com.github.zeng.alt.admin.query.api.dto.AbacPolicyCmd;
import com.github.zeng.alt.security.abac.client.cache.CachedAbacPolicyLoader;
import com.github.zeng.alt.security.abac.server.AbacPolicyService;
import com.github.zeng.alt.security.api.AuthHelper;
import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import io.vavr.control.Either;
import io.vavr.control.Option;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 工作台写入使用真实身份租户，管理员豁免不跨越租户边界。
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class AbacWorkbenchServiceTest {
    private final AbacWorkbenchRepository repository = mock(AbacWorkbenchRepository.class);
    private final AbacWorkbenchTemplate template = mock(AbacWorkbenchTemplate.class);
    private final AbacPolicyService policies = mock(AbacPolicyService.class);
    private final CachedAbacPolicyLoader cache = mock(CachedAbacPolicyLoader.class);
    private final AuthHelper auth = mock(AuthHelper.class);
    private final SecurityOperationCatalog catalog = mock(SecurityOperationCatalog.class);
    private final SecurityOperationVO operation =
            new SecurityOperationVO("user:update", "修改用户", "", List.of("Users#update"), false, "admin-application");
    private final AbacWorkbenchService service = new AbacWorkbenchService(repository, template, policies, cache, auth, catalog);

    @BeforeEach
    void authenticate() {
        final SecurityUser user = SecurityUser.builder().id("7").username("editor").tenant("t001").build();
        UserContextHolder.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(user, null, List.of()));
        TenantContextHolder.setTenantId("t001");
    }

    @AfterEach
    void clear() {
        UserContextHolder.clear();
        TenantContextHolder.clear();
    }

    @Test
    void rejectsMissingAuthorityBeforeReadingPolicies() {
        assertThatThrownBy(() -> service.listPolicies("user:update")).isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(repository, policies, template, cache);
    }

    @Test
    void adminStillCannotReadAnotherTenant() {
        TenantContextHolder.setTenantId("t002");
        when(auth.hasAdmin()).thenReturn(true);
        assertThatThrownBy(service::listPermissions).isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(repository);
    }

    @Test
    void ordinaryManagerCanOnlyReadCurrentTenant() {
        when(auth.hasAuthority("abac:policies:read")).thenReturn(true);
        when(catalog.find(SecurityOperationKind.ABAC, "user:update")).thenReturn(Option.of(operation));
        when(repository.listPolicies("t001", "user:update")).thenReturn(List.of());
        assertThat(service.listPolicies("user:update")).isEmpty();
        verify(repository).listPolicies("t001", "user:update");
    }

    @Test
    void onlyExposesPermissionsBoundToAbacMethods() {
        when(auth.hasAdmin()).thenReturn(true);
        when(catalog.list(SecurityOperationKind.ABAC)).thenReturn(List.of(operation));
        assertThat(service.listPermissions()).containsExactly(operation);
        verifyNoInteractions(repository);
    }

    @Test
    void refusesMetadataForPermissionOutsideCurrentTenant() {
        when(auth.hasAdmin()).thenReturn(true);
        when(catalog.find(SecurityOperationKind.ABAC, "foreign")).thenReturn(Option.none());
        assertThatThrownBy(() -> service.schema("foreign"))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(template);
    }

    @Test
    void invalidExpressionNeverReachesPolicyWriteOrCache() {
        when(auth.hasAdmin()).thenReturn(true);
        final AbacPolicyCmd command = new AbacPolicyCmd("user:update", "#missing == 1", true);
        when(template.validate(command)).thenReturn(Either.left(
                new com.github.zeng.alt.security.abac.AbacFailure("UNKNOWN_ATTRIBUTE", "未知变量")));
        assertThat(service.create(command).getLeft().code()).isEqualTo("UNKNOWN_ATTRIBUTE");
        verifyNoInteractions(policies, cache);
    }

    @Test
    void updatePreservesServerTenantAndPhase() {
        when(auth.hasAdmin()).thenReturn(true);
        final AbacPolicyCmd command = new AbacPolicyCmd("user:update", "returnObject == #id", false);
        when(template.validate(command)).thenReturn(Either.right(true));
        when(policies.update(any())).thenAnswer(invocation -> Either.right(invocation.getArgument(0)));
        final var updated = service.update("9", command).get();
        assertThat(updated.tenant()).isEqualTo("t001");
        assertThat(updated.preAuth()).isFalse();
    }
}
