package com.github.zeng.alt.admin.domain.command.handler;

import com.github.zeng.alt.admin.domain.command.AbacPolicyCmd;
import com.github.zeng.alt.admin.domain.command.AbacPolicyOrderCmd;
import com.github.zeng.alt.admin.domain.port.security.AbacManagementAccess;
import com.github.zeng.alt.admin.domain.port.security.AbacPolicyMaintenance;
import com.github.zeng.alt.admin.domain.model.value.AbacPolicyOrder;
import com.github.zeng.alt.admin.domain.port.repository.AbacPolicyRuleRepository;
import com.github.zeng.alt.security.abac.AbacFailure;
import com.github.zeng.alt.security.abac.event.AbacPolicyChangedEvent;
import com.github.zeng.alt.security.abac.policy.AbacPolicyQuery;
import com.github.zeng.alt.security.abac.server.AbacPolicyService;
import io.vavr.control.Either;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 策略写入校验表达式和租户下的权限归属。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class AbacPolicyCommandHandlerTest {
    private final AbacManagementAccess access = mock(AbacManagementAccess.class);
    private final AbacPolicyMaintenance maintenance = mock(AbacPolicyMaintenance.class);
    private final AbacPolicyService policies = mock(AbacPolicyService.class);
    private final AbacPolicyRuleRepository rules = mock(AbacPolicyRuleRepository.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final AbacPolicyCommandHandler commands = new AbacPolicyCommandHandler(
            access, maintenance, policies, rules, events);

    @Test
    void invalidExpressionNeverReachesPolicyWrite() {
        final var command = new AbacPolicyCmd("user:update", "#missing == 1", true);
        when(access.requireTenant("abac:policies:create")).thenReturn("t001");
        when(maintenance.validate("user:update", "#missing == 1", true))
                .thenReturn(Either.left(new AbacFailure("UNKNOWN_ATTRIBUTE", "未知变量")));

        assertThat(commands.create(command, null).getLeft().code()).isEqualTo("UNKNOWN_ATTRIBUTE");
        verifyNoInteractions(policies);
    }

    @Test
    void updatePreservesServerTenantAndPhase() {
        final var command = new AbacPolicyCmd("user:update", "returnObject == #p0", false);
        when(access.requireTenant("abac:policies:update")).thenReturn("t001");
        when(maintenance.validate("user:update", "returnObject == #p0", false)).thenReturn(Either.right(true));
        when(policies.update(any())).thenAnswer(invocation -> Either.right(invocation.getArgument(0)));

        final var updated = commands.update("9", command, null).get();
        assertThat(updated.tenant()).isEqualTo("t001");
        assertThat(updated.preAuth()).isFalse();
    }

    @Test
    void scopedUpdateCannotMoveAnotherPermissionsPolicy() {
        final var command = new AbacPolicyCmd("user:update", "true", true);
        when(access.requireTenant("abac:policies:update")).thenReturn("t001");
        when(access.requirePermissionId("admin-application", "user:update")).thenReturn(54L);
        when(maintenance.exists("t001", 54L, 9L)).thenReturn(false);

        assertThat(commands.update("9", command, "admin-application").getLeft().code()).isEqualTo("POLICY_NOT_FOUND");
        verifyNoInteractions(policies);
    }

    @Test
    void publishesPolicyChangeOnlyWhenThePositionChanges() {
        final var command = new AbacPolicyOrderCmd("admin", "user:update", true, 1);
        when(access.requireTenant("abac:policies:reorder")).thenReturn("t001");
        when(access.requirePermissionId("admin", "user:update")).thenReturn(54L);
        when(rules.listOrder("t001", 54L, true)).thenReturn(
                new AbacPolicyOrder(List.of(8L, 9L)), new AbacPolicyOrder(List.of(9L, 8L)));

        assertThat(commands.move(9L, command).get()).isTrue();
        assertThat(commands.move(9L, command).get()).isFalse();
        verify(rules).savePositions(Map.of(9L, 1, 8L, 2));
        verify(access, times(2)).requireLocalEditorService("admin");
        verify(events).publishEvent(new AbacPolicyChangedEvent(List.of(new AbacPolicyQuery("t001", "user:update"))));
    }
}
