package com.github.zeng.alt.admin.domain.service;

import com.github.zeng.alt.admin.domain.model.value.AbacPolicyOrder;
import com.github.zeng.alt.admin.domain.model.aggregate.AbacPolicyRule;
import com.github.zeng.alt.admin.domain.model.value.AbacPolicyTarget;
import com.github.zeng.alt.admin.domain.port.repository.AbacPolicyRuleRepository;
import com.github.zeng.alt.security.abac.AbacPolicy;
import com.github.zeng.alt.security.abac.server.AbacPolicyCreateCmd;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import io.vavr.control.Option;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 验证 ABAC 策略写入的租户边界以及追加、移动和补位规则。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class AbacPolicyWriteServiceTest {
    private static final AbacPolicyTarget BEFORE = new AbacPolicyTarget(1L, "user:update", true);
    private static final AbacPolicyTarget AFTER = new AbacPolicyTarget(2L, "user:read", false);
    private static final AbacPolicyCreateCmd CREATE = new AbacPolicyCreateCmd("t001", BEFORE.permission(), "true", true);
    private final AbacPolicyRuleRepository rules = mock(AbacPolicyRuleRepository.class);
    private final AbacPolicyWriteService store = new AbacPolicyWriteService(rules);

    @BeforeEach
    void setTenant() {
        TenantContextHolder.setTenantId("t001");
    }

    @AfterEach
    void clearTenant() {
        TenantContextHolder.clear();
    }

    @Test
    void rejectsForeignOrMissingTenantBeforeStorageAccess() {
        TenantContextHolder.setTenantId("t002");
        assertThat(store.create(CREATE).getLeft().code()).isEqualTo("TENANT_MISMATCH");
        assertThat(store.findById("t001", "11")).isEmpty();
        assertThat(store.update(policy(BEFORE)).getLeft().code()).isEqualTo("TENANT_MISMATCH");
        TenantContextHolder.clear();
        assertThat(store.delete("t001", "11").getLeft().code()).isEqualTo("TENANT_MISMATCH");
        verifyNoInteractions(rules);
    }

    @Test
    void rejectsInvalidOrMissingPolicyId() {
        when(rules.findById("t001", 11L)).thenReturn(Option.none());
        assertThat(store.findById("t001", "invalid")).isEmpty();
        assertThat(store.delete("t001", "11").getLeft().code()).isEqualTo("POLICY_NOT_FOUND");
        assertThat(store.update(policy(BEFORE)).getLeft().code()).isEqualTo("POLICY_NOT_FOUND");
        verify(rules, never()).findTarget(any(), org.mockito.ArgumentMatchers.anyBoolean());
    }

    @Test
    void createsAtTheEndOfTheTargetPhase() {
        when(rules.findTarget(BEFORE.permission(), true)).thenReturn(Option.of(BEFORE));
        when(rules.lastPosition("t001", BEFORE)).thenReturn(4);
        when(rules.save(any())).thenReturn(new AbacPolicyRule(Option.some(11L), "t001", BEFORE,
                Option.some("true"), Option.some(5)));

        assertThat(store.create(CREATE).get().id()).isEqualTo("11");
        final var written = ArgumentCaptor.forClass(AbacPolicyRule.class);
        final var order = inOrder(rules);
        order.verify(rules).lock("t001", Set.of(1L));
        order.verify(rules).lastPosition("t001", BEFORE);
        order.verify(rules).save(written.capture());
        assertThat(written.getValue().executionOrder()).isEqualTo(Option.some(5));
        assertThat(written.getValue().id()).isEmpty();
    }

    @Test
    void editsConditionAtTheCurrentPosition() {
        when(rules.findById("t001", 11L)).thenReturn(Option.of(previous()));
        when(rules.findTarget(BEFORE.permission(), true)).thenReturn(Option.of(BEFORE));
        when(rules.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(store.update(policy(BEFORE)).get().condition()).isEqualTo("false");
        verify(rules).save(new AbacPolicyRule(Option.some(11L), "t001", BEFORE, Option.some("false"), Option.some(4)));
        verify(rules, never()).lastPosition(any(), any());
        verify(rules, never()).savePositions(any());
    }

    @Test
    void movesToTheEndAndCompactsTheSourcePhase() {
        when(rules.findById("t001", 11L)).thenReturn(Option.of(previous()));
        when(rules.findTarget(AFTER.permission(), false)).thenReturn(Option.of(AFTER));
        when(rules.lastPosition("t001", AFTER)).thenReturn(3);
        when(rules.listOrder("t001", 1L, true)).thenReturn(new AbacPolicyOrder(List.of(22L, 33L)));
        when(rules.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(store.update(policy(AFTER)).get()).isEqualTo(policy(AFTER));
        final var order = inOrder(rules);
        order.verify(rules).lock("t001", Set.of(1L, 2L));
        order.verify(rules).save(new AbacPolicyRule(Option.some(11L), "t001", AFTER, Option.some("false"), Option.some(4)));
        order.verify(rules).savePositions(Map.of(22L, 1, 33L, 2));
    }

    @Test
    void deletesTheRuleAndCompactsItsPhase() {
        when(rules.findById("t001", 11L)).thenReturn(Option.of(previous()));
        when(rules.listOrder("t001", 1L, true)).thenReturn(new AbacPolicyOrder(List.of(22L)));

        assertThat(store.delete("t001", "11").get()).isTrue();
        final var order = inOrder(rules);
        order.verify(rules).lock("t001", Set.of(1L));
        order.verify(rules).delete(previous());
        order.verify(rules).savePositions(Map.of(22L, 1));
    }

    private AbacPolicyRule previous() {
        return new AbacPolicyRule(Option.some(11L), "t001", BEFORE, Option.some("true"), Option.some(4));
    }

    private AbacPolicy policy(AbacPolicyTarget target) {
        return new AbacPolicy("11", "t001", target.permission(), "false", target.preAuth());
    }
}
