package com.github.zeng.alt.admin.query.service;

import com.github.zeng.alt.admin.domain.command.TenantUpdateCmd;
import com.github.zeng.alt.admin.domain.event.TenantActivatedEvent;
import com.github.zeng.alt.admin.domain.port.query.TenantVO;
import com.github.zeng.alt.admin.infrastructure.repository.TenantManageRepository;
import com.github.zeng.alt.admin.infrastructure.tenantstore.PlatformTenantHelper;
import com.github.zeng.alt.admin.infrastructure.tenantstore.TenantConnectionTemplate;
import com.github.zeng.alt.admin.infrastructure.tenantstore.TenantDatabaseTemplate;
import com.github.zeng.alt.admin.infrastructure.tenantstore.TenantStoreTestHelper;
import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import com.github.zeng.alt.tenant.api.TenantRoutingRegistry;
import io.vavr.control.Either;
import io.vavr.control.Option;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 租户管理仅接受 master 的内置 1 号身份，并保护内置租户及已停用租户的生命周期。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class TenantManageServiceTest {
    private final TenantManageRepository repository = mock(TenantManageRepository.class);
    private final TenantRoutingRegistry routing = mock(TenantRoutingRegistry.class);
    private final TenantConnectionTemplate connections = mock(TenantConnectionTemplate.class);
    private final TenantDatabaseTemplate databases = mock(TenantDatabaseTemplate.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final TenantManageServiceImpl service = new TenantManageServiceImpl(
            repository, routing, connections, databases, new PlatformTenantHelper(), events
    );

    @AfterEach
    void clearContext() {
        UserContextHolder.clear();
        TenantContextHolder.clear();
    }

    @Test
    void rejectsAnonymousTenantAdministratorsAndOtherMasterAdministrators() {
        assertDenied();
        authenticate("t001", "1");
        assertDenied();
        authenticate("master", "2");
        assertDenied();
        verifyNoInteractions(repository, routing);
    }

    @Test
    void acceptsMasterIdentityAfterSwitchingWorkTenant() {
        authenticate("master", "1");
        TenantContextHolder.setTenantId("t001");
        final var command = TenantStoreTestHelper.createCommand("tenant_new", "新租户", true);
        final var selection = TenantStoreTestHelper.selection();
        when(connections.getSelection("primary", "BUSINESS_TEST")).thenReturn(Either.right(selection));
        when(databases.create(command, selection)).thenReturn(Either.right(selection));
        when(repository.create(command, selection, "admin")).thenReturn(tenant("tenant_new", true));
        assertThat(service.create(command).isRight()).isTrue();
        verify(routing).evict("tenant_new");
        verify(events).publishEvent(new TenantActivatedEvent("tenant_new"));
    }

    @Test
    void publishesActivationOnceWhenReenablingTenant() {
        authenticate("master", "1");
        final var command = new TenantUpdateCmd("租户", true);
        when(repository.findById("t001")).thenReturn(Option.of(tenant("t001", false)))
                .thenReturn(Option.of(tenant("t001", true)));
        when(repository.update(eq("t001"), eq(command), any())).thenReturn(tenant("t001", true));
        assertThat(service.update("t001", command).isRight()).isTrue();
        assertThat(service.update("t001", command).isRight()).isTrue();
        verify(events).publishEvent(new TenantActivatedEvent("t001"));
    }

    @Test
    void preventsDisablingOrDeletingMasterAndRejectsDuplicateIdentifiers() {
        authenticate("master", "1");
        assertThat(service.update("master", new TenantUpdateCmd("主租户", false)).getLeft())
                .contains("master");
        assertThat(service.delete("master").getLeft()).contains("master");
        when(repository.exists("tenant_old")).thenReturn(true);
        assertThat(service.create(TenantStoreTestHelper.createCommand("tenant_old", "旧租户", true)).isLeft()).isTrue();
        verify(repository, never()).create(any(), any(), any());
        verifyNoInteractions(routing);
    }

    @Test
    void requiresDisableBeforeSoftDeleteAndHandlesMissingTenants() {
        authenticate("master", "1");
        when(repository.findById("t001")).thenReturn(Option.of(tenant("t001", true)));
        assertThat(service.delete("t001").getLeft()).contains("停用");
        when(repository.findById("t001")).thenReturn(Option.of(tenant("t001", false)));
        assertThat(service.delete("t001").get()).isEqualTo("t001");
        verify(repository).delete(eq("t001"), eq("admin"));
        verify(routing).evict("t001");
        when(repository.findById("missing")).thenReturn(Option.none());
        assertThat(service.update("missing", new TenantUpdateCmd("不存在", true)).getLeft()).contains("不存在");
    }

    private void assertDenied() {
        assertThatThrownBy(() -> service.create(TenantStoreTestHelper.createCommand("tenant_new", "新租户", true)))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.update("t001", new TenantUpdateCmd("租户", false)))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.delete("t001")).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.page("", null, 1, 20)).isInstanceOf(AccessDeniedException.class);
    }

    private void authenticate(String tenant, String id) {
        final var authority = new SimpleGrantedAuthority("superAdmin");
        final var user = SecurityUser.builder().id(id).username("admin").tenant(tenant)
                .roles(authority).currentRole(authority).build();
        UserContextHolder.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(user, null, List.of()));
    }

    private TenantVO tenant(String id, boolean enabled) {
        return new TenantVO(id, "租户", "ROW", null, null, null, true, enabled, null, null, "primary", "主数据源", "H2", "BUSINESS_TEST");
    }
}
