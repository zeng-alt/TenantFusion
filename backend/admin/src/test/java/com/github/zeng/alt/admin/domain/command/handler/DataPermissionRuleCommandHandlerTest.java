package com.github.zeng.alt.admin.domain.command.handler;

import com.github.zeng.alt.admin.domain.command.DataPermissionRuleCmd;
import com.github.zeng.alt.admin.domain.event.DataPermissionRulesChangedEvent;
import com.github.zeng.alt.admin.domain.model.aggregate.DataPermissionRule;
import com.github.zeng.alt.admin.domain.model.value.DataPermissionRuleScope;
import com.github.zeng.alt.admin.domain.model.value.DataPermissionRuleTarget;
import com.github.zeng.alt.admin.domain.port.security.DataPermissionRuleAccess;
import com.github.zeng.alt.admin.domain.port.security.DataPermissionRuleGrantService;
import com.github.zeng.alt.admin.domain.port.repository.DataPermissionRuleRepository;
import com.github.zeng.alt.admin.domain.service.DataPermissionRuleValidationService;
import com.github.zeng.alt.security.data.core.DataPermissionScopeRegistry;
import io.vavr.control.Option;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 通过领域端口验证规则命令及其业务状态变化。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class DataPermissionRuleCommandHandlerTest {
    private static final DataPermissionRuleTarget TARGET = new DataPermissionRuleTarget(87L, "admin", "user", "operator");
    private final DataPermissionRuleRepository rules = mock(DataPermissionRuleRepository.class);
    private final DataPermissionRuleAccess access = mock(DataPermissionRuleAccess.class);
    private final DataPermissionRuleGrantService grants = mock(DataPermissionRuleGrantService.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final DataPermissionRuleValidationService validation = new DataPermissionRuleValidationService(
            rules, access, grants, new DataPermissionScopeRegistry(Stream.empty()));
    private final DataPermissionRuleCommandHandler handler = new DataPermissionRuleCommandHandler(
            rules, access, grants, validation, events);

    @BeforeEach
    void setUp() {
        when(access.requireTenant()).thenReturn("current");
        when(rules.lockTarget("current", null, TARGET.resource(), TARGET.roleCode())).thenReturn(Option.of(TARGET));
        when(grants.findEnabledRoleId("current", TARGET.roleCode())).thenReturn(Option.of(21L));
        when(rules.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void validatesRangeAndDepartmentsBeforeSaving() {
        assertThat(handler.create(command("UNREGISTERED", Set.of())).getLeft()).contains("已注册");
        assertThat(handler.create(command("SELF", Set.of(50L))).getLeft()).contains("只有指定部门");
        assertThat(handler.create(command("DEPT_SET", Set.of())).getLeft()).contains("有效部门");
        assertThat(handler.create(command("DEPT_SET", Set.of(50L))).getLeft()).contains("有效部门");
        verify(rules).containsEnabledDepartments("current", Set.of(50L));
        verify(rules, never()).save(any());
        verifyNoInteractions(events);
    }

    @Test
    void rejectsRulesForTheSystemAuthorizedRole() {
        when(access.isSystemAuthorized(TARGET.roleCode())).thenReturn(true);
        when(rules.findById("current", 99L)).thenReturn(Option.of(existingRule()));

        assertThat(handler.create(command("SELF", Set.of())).getLeft()).contains("系统授权");
        assertThat(handler.update(99L, command("SELF", Set.of())).getLeft()).contains("系统授权");
        verifyNoInteractions(grants, events);
        verify(rules, never()).save(any());
    }

    @Test
    void onlyUpdatesRulesFoundInTheCurrentTenant() {
        when(rules.findById("current", 99L)).thenReturn(Option.none());
        assertThat(handler.update(99L, command("SELF", Set.of())).getLeft()).isEqualTo("数据权限规则不存在");
        verifyNoInteractions(grants, events);
    }

    @Test
    void changesTheRoleAndClearsThePreviousDepartmentSelection() {
        final var previous = existingRule();
        when(rules.findById("current", 99L)).thenReturn(Option.of(previous));

        final var updated = handler.update(99L, command("SELF", Set.of())).get();

        assertThat(updated.id()).isEqualTo(previous.id());
        assertThat(updated.tenant()).isEqualTo(previous.tenant());
        assertThat(updated.scope()).isEqualTo(new DataPermissionRuleScope("SELF", Set.of()));
        assertThat(previous.scope().departmentIds()).containsExactly(50L);
        verify(grants).grant("current", TARGET, 21L);
        verify(rules).save(updated);
        verify(events).publishEvent(new DataPermissionRulesChangedEvent("current", Set.of(previous.target(), TARGET)));
    }

    @Test
    void deletesTheExistingRuleAndPublishesItsTarget() {
        final var rule = existingRule();
        when(rules.findById("current", 99L)).thenReturn(Option.of(rule));

        assertThat(handler.delete(99L).get()).isTrue();
        verify(rules).delete(rule);
        verify(events).publishEvent(new DataPermissionRulesChangedEvent("current", Set.of(rule.target())));
    }

    private DataPermissionRuleCmd command(String scope, Set<Long> departments) {
        return new DataPermissionRuleCmd(TARGET.resource(), TARGET.roleCode(), scope, departments, true, null);
    }

    private DataPermissionRule existingRule() {
        return new DataPermissionRule(Option.of(99L), "current",
                new DataPermissionRuleTarget(87L, "admin", "user", "previous"),
                new DataPermissionRuleScope("DEPT_SET", Set.of(50L)), true);
    }
}
