package com.github.zeng.alt.admin.domain.command.handler;

import com.github.zeng.alt.admin.domain.event.AbacRoleGrantsChangedEvent;
import com.github.zeng.alt.admin.domain.model.value.AbacRole;
import com.github.zeng.alt.admin.domain.model.entity.AbacRoleGrant;
import com.github.zeng.alt.admin.domain.port.security.AbacManagementAccess;
import com.github.zeng.alt.admin.domain.port.repository.AbacRoleGrantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 角色授权变更仅对有效角色写入，并在实际变更后发布事件。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class AbacRoleGrantCommandHandlerTest {
    private final AbacManagementAccess access = mock(AbacManagementAccess.class);
    private final AbacRoleGrantRepository grants = mock(AbacRoleGrantRepository.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final AbacRoleGrantCommandHandler commands = new AbacRoleGrantCommandHandler(access, grants, events);

    @BeforeEach
    void scope() {
        when(access.requireRoleGrantTenant()).thenReturn("t001");
        when(access.requireLocalPermissionId("user:update")).thenReturn(54L);
    }

    @Test
    void revokesAndGrantsBeforePublishingTheChangedRoles() {
        final var removed = new AbacRoleGrant(5L, 6L, "USER", true);
        final var allowed = new AbacRole(7L, "AUDITOR");
        final var desired = Set.of("AUDITOR");
        when(grants.listGrants("t001", 54L)).thenReturn(List.of(removed));
        when(grants.listEnabledRoles("t001", desired)).thenReturn(List.of(allowed));

        assertThat(commands.update("user:update", desired).get()).isEqualTo(desired);
        final var order = inOrder(grants, events);
        order.verify(grants).revoke(removed);
        order.verify(grants).grant("t001", 54L, allowed);
        order.verify(events).publishEvent(new AbacRoleGrantsChangedEvent("t001", "user:update", desired));
    }

    @Test
    void unchangedGrantsDoNotPublishEvents() {
        final var desired = Set.of("AUDITOR");
        when(grants.listGrants("t001", 54L)).thenReturn(List.of(new AbacRoleGrant(5L, 7L, "AUDITOR", true)));
        when(grants.listEnabledRoles("t001", desired)).thenReturn(List.of(new AbacRole(7L, "AUDITOR")));

        assertThat(commands.update("user:update", desired).get()).isEqualTo(desired);
        verifyNoInteractions(events);
    }

    @Test
    void rejectsUnavailableRolesBeforePublishingEvents() {
        final var desired = Set.of("UNKNOWN");
        when(grants.listEnabledRoles("t001", desired)).thenReturn(List.of());

        assertThat(commands.update("user:update", desired).getLeft()).isEqualTo("请选择当前租户的有效角色");
        verifyNoInteractions(events);
    }
}
