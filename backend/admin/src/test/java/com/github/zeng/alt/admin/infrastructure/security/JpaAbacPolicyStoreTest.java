package com.github.zeng.alt.admin.infrastructure.security;

import com.github.zeng.alt.admin.infrastructure.entity.AbacPermissionResource;
import com.github.zeng.alt.admin.infrastructure.entity.PolicyRule;
import com.github.zeng.alt.admin.infrastructure.repository.PolicyRuleRepository;
import com.github.zeng.alt.security.abac.AbacPolicy;
import com.github.zeng.alt.security.abac.server.AbacPolicyCreateCmd;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import io.vavr.control.Option;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * 策略写入的租户边界、权限解析、软删除委托测试。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
@ExtendWith(MockitoExtension.class)
class JpaAbacPolicyStoreTest {

    @Mock
    private PolicyRuleRepository repository;
    @Mock
    private SecurityOperationCatalog catalog;
    @Mock
    private JpaAbacPolicyOrderRepository orders;

    private final AbacPolicyMapper mapper = Mappers.getMapper(AbacPolicyMapper.class);
    private final AbacPolicyCreateCmd cmd = new AbacPolicyCreateCmd("t001",
                "user:update",
                "principal['deptId'] == resource['deptId']",
                true);
    private JpaAbacPolicyStore store;

    @BeforeEach
    void setUp() {
        TenantContextHolder.clear();
        TenantContextHolder.setTenantId("t001");
        store = new JpaAbacPolicyStore(repository, catalog, mapper, orders);
        org.mockito.Mockito.lenient().when(catalog.serviceId()).thenReturn("admin");
    }

    @AfterEach
    void clearTenantContext() {
        TenantContextHolder.clear();
    }

    @Test
    void shouldReadPreviousPolicyForScopedChangeNotifications() {
        when(repository.findBusinessRule(11L, "t001", "admin")).thenReturn(Option.of(rule(11L, "true")));
        final AbacPolicy previous = store.findById("t001", "11").get();
        assertThat(previous.id()).isEqualTo("11");
        assertThat(previous.tenant()).isEqualTo("t001");
        assertThat(previous.permission()).isEqualTo("user:update");
    }

    @Test
    void shouldNotReadPreviousPolicyOutsideCurrentTenantOrForInvalidId() {
        assertThat(store.findById("t002", "11")).isEmpty();
        assertThat(store.findById("t001", "invalid")).isEmpty();
        verifyNoInteractions(repository, catalog);
    }

    @Test
    void shouldRejectForeignTenantBeforeAnyStorageAccess() {
        TenantContextHolder.setTenantId("t002");

        assertThat(store.create(cmd).getLeft().code()).isEqualTo("TENANT_MISMATCH");
        assertThat(store.update(policy("11", "t001")).getLeft().code()).isEqualTo("TENANT_MISMATCH");
        assertThat(store.delete("t001", "11").getLeft().code()).isEqualTo("TENANT_MISMATCH");

        verifyNoInteractions(repository, catalog);
    }

    @Test
    void shouldRejectMissingCurrentTenant() {
        TenantContextHolder.clear();

        assertThat(store.create(cmd).getLeft().code()).isEqualTo("TENANT_MISMATCH");

        verifyNoInteractions(repository, catalog);
    }

    @Test
    void shouldCreateRuleWithResolvedPermission() {
        when(catalog.findPermission(SecurityOperationKind.ABAC, "user:update")).thenReturn(Option.of(permission()));
        when(orders.nextPosition("t001", 1L, true)).thenReturn(2);
        when(repository.save(any(PolicyRule.class))).thenAnswer(invocation -> {
            final PolicyRule rule = invocation.getArgument(0);
            rule.setPolicyRuleId(11L);
            return rule;
        });

        final var created = store.create(cmd).get();

        final var captor = ArgumentCaptor.forClass(PolicyRule.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getCondition()).isEqualTo(cmd.condition());
        assertThat(captor.getValue().getTenantBy()).isEqualTo("t001");
        assertThat(captor.getValue().getPreAuth()).isTrue();
        assertThat(captor.getValue().getExecutionOrder()).isEqualTo(2);
        assertThat(captor.getValue().getPermission().getCode()).isEqualTo("user:update");
        assertThat(created.id()).isEqualTo("11");
        assertThat(created.tenant()).isEqualTo("t001");
        assertThat(created.permission()).isEqualTo("user:update");
        assertThat(created.condition()).isEqualTo(cmd.condition());
        verify(catalog).findPermission(SecurityOperationKind.ABAC, "user:update");
        verifyNoMoreInteractions(repository);
    }

    @Test
    void shouldRejectUnknownPermission() {
        when(catalog.findPermission(SecurityOperationKind.ABAC, "user:update")).thenReturn(Option.none());

        assertThat(store.create(cmd).getLeft().code()).isEqualTo("PERMISSION_NOT_FOUND");

        verifyNoInteractions(repository);
    }

    @Test
    void shouldUpdateConditionAndPermissionOnManagedRule() {
        final var rule = rule(11L, "true");
        when(repository.findBusinessRule(11L, "t001", "admin")).thenReturn(Option.of(rule));
        when(catalog.findPermission(SecurityOperationKind.ABAC, "user:update")).thenReturn(Option.of(permission()));
        when(repository.save(rule)).thenReturn(rule);
        final var updated = new AbacPolicy("11", "t001", "user:update", "false", false);

        assertThat(store.update(updated).get()).isEqualTo(updated);
        assertThat(rule.getCondition()).isEqualTo("false");
        assertThat(rule.getPreAuth()).isFalse();

        verify(repository).findBusinessRule(11L, "t001", "admin");
        verify(repository).save(rule);
        verify(catalog).findPermission(SecurityOperationKind.ABAC, "user:update");
        verifyNoMoreInteractions(repository);
    }

    @Test
    void shouldReportMissingPolicyForUnknownOrMalformedId() {
        when(repository.findBusinessRule(404L, "t001", "admin")).thenReturn(Option.none());

        assertThat(store.update(policy("404", "t001")).getLeft().code()).isEqualTo("POLICY_NOT_FOUND");
        assertThat(store.update(policy("abc", "t001")).getLeft().code()).isEqualTo("POLICY_NOT_FOUND");
        assertThat(store.delete("t001", "404").getLeft().code()).isEqualTo("POLICY_NOT_FOUND");

        verify(catalog, never()).findPermission(any(), any());
    }

    @Test
    void shouldRejectUpdateToUnknownPermission() {
        when(repository.findBusinessRule(11L, "t001", "admin")).thenReturn(Option.of(rule(11L, "true")));
        when(catalog.findPermission(SecurityOperationKind.ABAC, "user:update")).thenReturn(Option.none());

        assertThat(store.update(policy("11", "t001")).getLeft().code()).isEqualTo("PERMISSION_NOT_FOUND");

        verify(repository, never()).save(any());
    }

    @Test
    void shouldDelegateDeletionToRepositorySoftDelete() {
        final var rule = rule(11L, "true");
        when(repository.findBusinessRule(11L, "t001", "admin")).thenReturn(Option.of(rule));

        assertThat(store.delete("t001", "11").get()).isTrue();

        verify(repository).findBusinessRule(11L, "t001", "admin");
        verify(repository).delete(rule);
        verifyNoMoreInteractions(repository);
    }

    private AbacPolicy policy(String id, String tenant) {
        return new AbacPolicy(id, tenant, "user:update", "true", true);
    }

    private AbacPermissionResource permission() {
        final var permission = new AbacPermissionResource();
        permission.setPermissionId(1L);
        permission.setCode("user:update");
        return permission;
    }

    private PolicyRule rule(Long id, String condition) {
        final var rule = new PolicyRule();
        rule.setPolicyRuleId(id);
        rule.setTenantBy("t001");
        rule.setCondition(condition);
        rule.setPermission(permission());
        return rule;
    }
}
