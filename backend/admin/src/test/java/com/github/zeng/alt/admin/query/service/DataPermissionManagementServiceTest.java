package com.github.zeng.alt.admin.query.service;

import com.github.zeng.alt.admin.infrastructure.entity.DataPermissionEntity;
import com.github.zeng.alt.admin.infrastructure.entity.DataPermissionResource;
import com.github.zeng.alt.admin.infrastructure.entity.Role;
import com.github.zeng.alt.admin.infrastructure.repository.DataPermissionRepository;
import com.github.zeng.alt.admin.infrastructure.repository.DepartmentRepository;
import com.github.zeng.alt.admin.infrastructure.repository.RoleRepository;
import com.github.zeng.alt.admin.infrastructure.security.AdminAbacService;
import com.github.zeng.alt.admin.infrastructure.security.BusinessPermissionGrantService;
import com.github.zeng.alt.admin.infrastructure.security.SecurityOperationCatalog;
import com.github.zeng.alt.admin.domain.model.UserDataPermission;
import com.github.zeng.alt.admin.domain.model.DataPermissionPageQuery;
import com.github.zeng.alt.admin.domain.model.DataPermissionRoleOptionsVO.RoleVO;
import com.github.zeng.alt.admin.query.api.dto.DataPermissionRuleCmd;
import com.github.zeng.alt.admin.query.service.transformation.DataPermissionMapper;
import com.github.zeng.alt.security.api.AuthHelper;
import com.github.zeng.alt.security.api.AuthorityResolver;
import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.security.core.AuthHelperImpl;
import com.github.zeng.alt.security.core.properties.SecurityProperties;
import com.github.zeng.alt.security.data.scope.StandardDataPermissionScope;
import com.github.zeng.alt.security.data.core.DataPermissionProperties;
import com.github.zeng.alt.security.data.core.DataPermissionScopeRegistry;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import io.vavr.control.Either;
import io.vavr.control.Option;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.data.domain.PageImpl;

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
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
    private final RoleRepository roles = mock(RoleRepository.class);
    private final SecurityProperties security = new SecurityProperties();
    private final DataPermissionProperties properties = new DataPermissionProperties();
    private final Role role = new Role();
    private final DataPermissionResource permission = new DataPermissionResource();
    private final DataPermissionManagementService service = new DataPermissionManagementService(
            rules, departments, new DataPermissionAccessService(users, auth, security, properties, roles),
            Mappers.getMapper(DataPermissionMapper.class), catalog, grants,
            new DataPermissionScopeRegistry(Stream.empty()));

    @AfterEach
    void clearTenant() {
        TenantContextHolder.clear();
    }

    @Test
    void deniesRuleAccessForNonAdministrators() {
        assertThatThrownBy(() -> service.delete(50L))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
        assertThatThrownBy(service::roleOptions).isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
        verifyNoInteractions(rules, grants, departments, roles);
    }

    @Test
    void rejectsDepartmentsOutsideTheCurrentTenant() {
        authenticateAdmin();
        when(departments.countByTenantByAndDeptIdInAndEnabledTrue("current", Set.of(50L))).thenReturn(0L);

        assertThat(service.create(command(StandardDataPermissionScope.DEPT_SET.code(), Set.of(50L))).getLeft())
                .isEqualTo("请选择当前租户的有效部门");
        verifyNoInteractions(rules);
    }

    @Test
    void rejectsUnregisteredScopeCodesBeforeSaving() {
        authenticateAdmin();
        assertThat(service.create(command("UNREGISTERED", Set.of())).getLeft()).contains("已注册");
        verifyNoInteractions(rules, departments);
    }

    @Test
    void onlyUpdatesRecordsFromTheCurrentTenant() {
        authenticateAdmin();
        when(rules.findBusinessRule(99L, "current"))
                .thenReturn(Option.none());

        assertThat(service.update(99L, command(StandardDataPermissionScope.SELF.code(), Set.of())).getLeft())
                .isEqualTo("数据权限规则不存在");
        verifyNoInteractions(grants, departments);
    }

    @Test
    void updatesScopeAndClearsThePreviousDepartmentSelection() {
        authenticateAdmin();
        configureAdministratorAll();
        final var rule = new DataPermissionEntity();
        rule.setDataPermissionId(99L);
        rule.setPermission(permission);
        rule.setRoleCode("operator");
        rule.getDepartmentIds().add(50L);
        when(rules.findBusinessRule(99L, "current"))
                .thenReturn(Option.of(rule));

        final var updated = service.update(99L, command(StandardDataPermissionScope.SELF.code(), Set.of())).get();

        assertThat(updated.scope()).isEqualTo(StandardDataPermissionScope.SELF.code());
        assertThat(updated.departmentIds()).isEmpty();
        assertThat(updated.systemAuthorized()).isFalse();
        assertThat(rule.getDepartmentIds()).isEmpty();
        verify(grants).findEnabledRole("current", "operator");
        verify(grants).grant("current", role, permission);
    }

    @Test
    void rejectsCreatingOrUpdatingRulesForTheSystemAuthorizedRole() {
        authenticateAdmin();
        configureAdministratorAll();
        when(rules.findBusinessRule(99L, "current")).thenReturn(Option.of(new DataPermissionEntity()));
        final var command = command("CONFIGURED-ADMIN", StandardDataPermissionScope.SELF.code(), Set.of());

        assertThat(service.create(command).getLeft()).contains("系统授权");
        assertThat(service.update(99L, command).getLeft()).contains("系统授权");
        verifyNoInteractions(grants);
    }

    @Test
    void sharesTheEffectiveRoleConfigurationBetweenOptionsAndExistingRules() {
        authenticateAdmin();
        configureAdministratorAll();
        when(roles.findOptionsByTenantByAndEnabledTrueOrderByRoleSortAscCodeAsc("current")).thenReturn(List.of(
                new RoleVO("admin", "普通管理角色"), new RoleVO("CONFIGURED-ADMIN", "系统管理员")));
        final var query = new DataPermissionPageQuery(null, null, 1, 10, null, null);
        final var rule = new DataPermissionEntity();
        rule.setPermission(permission);
        rule.setRoleCode("CONFIGURED-ADMIN");
        when(rules.page(eq("current"), eq(query), eq(""), any())).thenReturn(new PageImpl<>(List.of(rule)));

        assertThat(service.roleOptions().roles()).extracting(RoleVO::code).containsExactly("admin");
        assertThat(service.roleOptions().administratorAll()).isTrue();
        assertThat(service.page(query).getContent().getFirst().systemAuthorized()).isTrue();

        properties.setAdministratorAll(false);

        assertThat(service.roleOptions().roles()).extracting(RoleVO::code).containsExactly("admin", "CONFIGURED-ADMIN");
        assertThat(service.roleOptions().administratorAll()).isFalse();
        assertThat(service.page(query).getContent().getFirst().systemAuthorized()).isFalse();
        when(grants.findEnabledRole("current", "CONFIGURED-ADMIN")).thenReturn(Option.of(role));
        when(rules.findBusinessRule(99L, "current")).thenReturn(Option.of(rule));
        when(rules.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        final var command = command("CONFIGURED-ADMIN", StandardDataPermissionScope.SELF.code(), Set.of());
        assertThat(service.create(command).get().systemAuthorized()).isFalse();
        assertThat(service.update(99L, command).get().systemAuthorized()).isFalse();
    }

    private void configureAdministratorAll() {
        security.getAdmin().setCode("configured-admin");
        properties.setAdministratorAll(true);
        final var helper = new AuthHelperImpl(security, new StaticListableBeanFactory().getBeanProvider(AuthorityResolver.class));
        when(auth.hasAdminRole(any())).thenAnswer(invocation -> helper.hasAdminRole(invocation.getArgument(0)));
    }

    private void authenticateAdmin() {
        TenantContextHolder.setTenantId("current");
        when(auth.hasAdmin()).thenReturn(true);
        when(users.getAuthenticatedUser(any())).thenReturn(Either.right(mock(SecurityUser.class)));
        when(catalog.serviceId()).thenReturn("admin");
        permission.setPermissionId(87L);
        permission.setCode(UserDataPermission.LIST);
        when(catalog.findDataPermissionForUpdate("admin", UserDataPermission.LIST)).thenReturn(Option.of(permission));
        when(grants.findEnabledRole("current", "operator")).thenReturn(Option.of(role));
    }

    private DataPermissionRuleCmd command(String scope, Set<Long> departments) {
        return command("operator", scope, departments);
    }

    private DataPermissionRuleCmd command(String roleCode, String scope, Set<Long> departments) {
        return new DataPermissionRuleCmd(UserDataPermission.LIST, roleCode, scope, departments, true, null);
    }
}
