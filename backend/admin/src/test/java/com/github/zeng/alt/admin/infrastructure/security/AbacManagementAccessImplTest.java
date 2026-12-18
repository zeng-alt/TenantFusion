package com.github.zeng.alt.admin.infrastructure.security;

import com.github.zeng.alt.admin.infrastructure.entity.AbacPermissionResource;
import com.github.zeng.alt.security.api.AuthHelper;
import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import io.vavr.control.Option;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 工作台写入使用真实身份租户，管理员豁免不跨越租户边界。
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class AbacManagementAccessImplTest {
    private final AuthHelper auth = mock(AuthHelper.class);
    private final SecurityOperationCatalog catalog = mock(SecurityOperationCatalog.class);
    private final AbacManagementAccessImpl access = new AbacManagementAccessImpl(auth, mock(SecuritySubjectResolver.class), catalog);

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
        assertThatThrownBy(() -> access.requireTenant("abac:policies:read")).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void adminStillCannotReadAnotherTenant() {
        TenantContextHolder.setTenantId("t002");
        when(auth.hasAdmin()).thenReturn(true);
        assertThatThrownBy(() -> access.requireTenant("abac:permissions:read")).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void ordinaryManagerCanOnlyReadCurrentTenant() {
        when(auth.hasAuthority("abac:policies:read")).thenReturn(true);
        assertThat(access.requireTenant("abac:policies:read")).isEqualTo("t001");
    }

    @Test
    void refusesMetadataForPermissionOutsideCurrentTenant() {
        when(catalog.findPermission(SecurityOperationKind.ABAC, "foreign")).thenReturn(Option.none());
        assertThatThrownBy(() -> access.requireLocalPermissionId("foreign"))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void resolvesPolicyPageUsingTheSelectedServiceAndCode() {
        final var permission = new AbacPermissionResource();
        permission.setPermissionId(54L);
        when(catalog.findPermission(SecurityOperationKind.ABAC, "workflow", "user:update"))
                .thenReturn(Option.of(permission));
        assertThat(access.requirePermissionId("workflow", "user:update")).isEqualTo(54L);
    }

    @Test
    void blocksForeignServiceFromReusingTheLocalEditorMetadata() {
        when(catalog.serviceId()).thenReturn("admin-application");
        assertThatThrownBy(() -> access.requireLocalEditorService("workflow"))
                .isInstanceOf(AccessDeniedException.class);
    }
}
