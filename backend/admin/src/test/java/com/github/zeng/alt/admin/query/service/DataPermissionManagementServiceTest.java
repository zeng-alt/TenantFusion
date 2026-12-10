package com.github.zeng.alt.admin.query.service;

import com.github.zeng.alt.admin.infrastructure.entity.DataPermissionEntity;
import com.github.zeng.alt.admin.infrastructure.entity.DataPermissionResource;
import com.github.zeng.alt.admin.infrastructure.entity.Role;
import com.github.zeng.alt.admin.infrastructure.repository.DataPermissionRepository;
import com.github.zeng.alt.admin.infrastructure.repository.DepartmentRepository;
import com.github.zeng.alt.admin.infrastructure.security.AdminAbacService;
import com.github.zeng.alt.admin.infrastructure.security.SecurityOperationCatalog;
import com.github.zeng.alt.admin.infrastructure.security.SecurityOperationKind;
import com.github.zeng.alt.admin.query.api.UserDataPermission;
import com.github.zeng.alt.admin.query.api.dto.DataPermissionRuleCmd;
import com.github.zeng.alt.admin.query.service.transformation.DataPermissionMapper;
import com.github.zeng.alt.security.api.AuthHelper;
import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.security.data.DataPermissionScope;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import io.vavr.control.Either;
import io.vavr.control.Option;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 验证规则维护的管理员入口和当前租户边界。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class DataPermissionManagementServiceTest {
    private final DataPermissionRepository rules = mock(DataPermissionRepository.class);
    private final DepartmentRepository departments = mock(DepartmentRepository.class);
    private final AdminAbacService users = mock(AdminAbacService.class);
    private final AuthHelper auth = mock(AuthHelper.class);
    private final SecurityOperationCatalog catalog = mock(SecurityOperationCatalog.class);
    private final BusinessPermissionGrantService grants = mock(BusinessPermissionGrantService.class);
    private final Role role = new Role();
    private final DataPermissionResource permission = new DataPermissionResource();
    private final DataPermissionManagementService service = new DataPermissionManagementService(
            rules, departments, users, auth, Mappers.getMapper(DataPermissionMapper.class), catalog, grants);

    @AfterEach
    void clearTenant() {
        TenantContextHolder.clear();
    }

    @Test
    void deniesRuleAccessForNonAdministrators() {
        assertThatThrownBy(() -> service.delete(50L))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
        verifyNoInteractions(rules, grants, departments);
    }

    @Test
    void rejectsDepartmentsOutsideTheCurrentTenant() {
        authenticateAdmin();
        when(departments.countByTenantByAndDeptIdInAndEnabledTrue("current", Set.of(50L))).thenReturn(0L);

        assertThat(service.create(command(DataPermissionScope.DEPT_SET, Set.of(50L))).getLeft())
                .isEqualTo("请选择当前租户的有效部门");
        verifyNoInteractions(rules);
    }

    @Test
    void onlyUpdatesRecordsFromTheCurrentTenant() {
        authenticateAdmin();
        when(rules.findBusinessRule(99L, "current"))
                .thenReturn(Option.none());

        assertThat(service.update(99L, command(DataPermissionScope.SELF, Set.of())).getLeft())
                .isEqualTo("数据权限规则不存在");
        verifyNoInteractions(grants, departments);
    }

    @Test
    void updatesScopeAndClearsThePreviousDepartmentSelection() {
        authenticateAdmin();
        final var rule = new DataPermissionEntity();
        rule.setDataPermissionId(99L);
        rule.getDepartmentIds().add(50L);
        when(rules.findBusinessRule(99L, "current"))
                .thenReturn(Option.of(rule));

        final var updated = service.update(99L, command(DataPermissionScope.SELF, Set.of())).get();

        assertThat(updated.scope()).isEqualTo(DataPermissionScope.SELF);
        assertThat(updated.departmentIds()).isEmpty();
        assertThat(rule.getDepartmentIds()).isEmpty();
        verify(grants).findEnabledRole("current", "operator");
        verify(grants).grant("current", role, permission);
    }

    private void authenticateAdmin() {
        TenantContextHolder.setTenantId("current");
        when(auth.hasAdmin()).thenReturn(true);
        when(users.getAuthenticatedUser(any())).thenReturn(Either.right(mock(SecurityUser.class)));
        when(catalog.serviceId()).thenReturn("admin");
        permission.setCode(UserDataPermission.LIST);
        when(catalog.findPermission(SecurityOperationKind.DATA, "admin", UserDataPermission.LIST)).thenReturn(Option.of(permission));
        when(grants.findEnabledRole("current", "operator")).thenReturn(Option.of(role));
    }

    private DataPermissionRuleCmd command(DataPermissionScope scope, Set<Long> departments) {
        return new DataPermissionRuleCmd(UserDataPermission.LIST, "operator", scope, departments, true, null);
    }
}
