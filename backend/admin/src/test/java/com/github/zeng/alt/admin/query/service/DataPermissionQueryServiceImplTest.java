package com.github.zeng.alt.admin.query.service;

import com.github.zeng.alt.admin.domain.port.query.DataPermissionCatalogQuery;
import com.github.zeng.alt.admin.domain.port.query.DataPermissionCatalogVO;
import com.github.zeng.alt.admin.domain.port.query.DataPermissionPageQuery;
import com.github.zeng.alt.admin.domain.port.query.DataPermissionRoleOptionsVO.RoleVO;
import com.github.zeng.alt.admin.infrastructure.entity.DataPermissionEntity;
import com.github.zeng.alt.admin.infrastructure.entity.DataPermissionResource;
import com.github.zeng.alt.admin.infrastructure.repository.DataPermissionRepository;
import com.github.zeng.alt.admin.infrastructure.repository.RoleRepository;
import com.github.zeng.alt.admin.infrastructure.security.DataPermissionAccessService;
import com.github.zeng.alt.admin.infrastructure.security.SecurityOperationCatalog;
import com.github.zeng.alt.admin.infrastructure.security.SecuritySubjectResolver;
import com.github.zeng.alt.admin.query.service.transformation.DataPermissionMapper;
import com.github.zeng.alt.security.api.AuthHelper;
import com.github.zeng.alt.security.api.AuthorityResolver;
import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.security.core.AuthHelperImpl;
import com.github.zeng.alt.security.core.properties.SecurityProperties;
import com.github.zeng.alt.security.data.core.DataPermissionProperties;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import io.vavr.control.Either;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 验证规则查询的租户权限和系统授权标记。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class DataPermissionQueryServiceImplTest {
    private final DataPermissionRepository rules = mock(DataPermissionRepository.class);
    private final SecuritySubjectResolver users = mock(SecuritySubjectResolver.class);
    private final AuthHelper auth = mock(AuthHelper.class);
    private final RoleRepository roles = mock(RoleRepository.class);
    private final SecurityProperties security = new SecurityProperties();
    private final DataPermissionProperties properties = new DataPermissionProperties();
    private final DataPermissionAccessService access = new DataPermissionAccessService(users, auth, security, properties, roles);
    private final SecurityOperationCatalog catalog = mock(SecurityOperationCatalog.class);
    private final DataPermissionQueryServiceImpl queries = new DataPermissionQueryServiceImpl(rules, access,
            Mappers.getMapper(DataPermissionMapper.class), catalog);

    @AfterEach
    void clearTenant() {
        TenantContextHolder.clear();
    }

    @Test
    void deniesRoleOptionsForNonAdministrators() {
        assertThatThrownBy(queries::roleOptions).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> queries.pageMatrix(new DataPermissionCatalogQuery()))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(rules, roles, catalog);
    }

    @Test
    void keepsUnassignedResourcesAndSeparatesIdenticalCodesByResourceId() {
        TenantContextHolder.setTenantId("current");
        when(auth.hasAdmin()).thenReturn(true);
        when(users.getAuthenticatedUser(any())).thenReturn(Either.right(mock(SecurityUser.class)));
        final var query = new DataPermissionCatalogQuery();
        final var resources = List.of(
                new DataPermissionCatalogVO(101L, "user", "用户", "user", "admin", true),
                new DataPermissionCatalogVO(103L, "user", "用户", "user", "workflow", true));
        when(catalog.pageDataOperations(query)).thenReturn(new PageImpl<>(resources, PageRequest.of(1, 2), 7));
        final var permission = new DataPermissionResource();
        permission.setPermissionId(103L);
        final var rule = new DataPermissionEntity();
        rule.setPermission(permission);
        rule.setDataPermissionId(302L);
        rule.setRoleCode("operator");
        rule.setScope("DEPT_SET");
        rule.setDepartmentIds(Set.of(51L, 52L));
        rule.setEnabled(false);
        when(rules.listByPermissionIds("current", List.of(101L, 103L))).thenReturn(List.of(rule));

        final var page = queries.pageMatrix(query);

        assertThat(page.getTotalElements()).isEqualTo(7);
        assertThat(page.getNumber()).isEqualTo(1);
        assertThat(page.getContent().getFirst().rules()).isEmpty();
        final var row = page.getContent().getLast();
        assertThat(row.id()).isEqualTo(103L);
        assertThat(row.serviceId()).isEqualTo("workflow");
        assertThat(row.resourceName()).isEqualTo("用户");
        assertThat(row.rules()).containsOnlyKeys("operator");
        final var cell = row.rules().get("operator");
        assertThat(cell.id()).isEqualTo(302L);
        assertThat(cell.enabled()).isFalse();
        assertThat(cell.scope()).isEqualTo("DEPT_SET");
        assertThat(cell.departmentIds()).containsExactlyInAnyOrder(51L, 52L);
    }

    @Test
    void skipsRuleQueryForAnEmptyPage() {
        TenantContextHolder.setTenantId("current");
        when(auth.hasAdmin()).thenReturn(true);
        when(users.getAuthenticatedUser(any())).thenReturn(Either.right(mock(SecurityUser.class)));
        final var query = new DataPermissionCatalogQuery();
        when(catalog.pageDataOperations(query)).thenReturn(new PageImpl<>(List.of()));
        assertThat(queries.pageMatrix(query)).isEmpty();
        verifyNoInteractions(rules, roles);
    }

    @Test
    void sharesTheEffectiveRoleConfigurationBetweenOptionsAndExistingRules() {
        TenantContextHolder.setTenantId("current");
        when(auth.hasAdmin()).thenReturn(true);
        when(users.getAuthenticatedUser(any())).thenReturn(Either.right(mock(SecurityUser.class)));
        security.getAdmin().setCode("configured-admin");
        properties.setAdministratorAll(true);
        final var helper = new AuthHelperImpl(security, new StaticListableBeanFactory().getBeanProvider(AuthorityResolver.class));
        when(auth.hasAdminRole(any())).thenAnswer(invocation -> helper.hasAdminRole(invocation.getArgument(0)));
        when(roles.findOptionsByTenantByAndEnabledTrueOrderByRoleSortAscCodeAsc("current")).thenReturn(List.of(
                new RoleVO("admin", "普通管理角色"), new RoleVO("CONFIGURED-ADMIN", "系统管理员")));
        final var query = new DataPermissionPageQuery();
        final var rule = new DataPermissionEntity();
        rule.setPermission(new DataPermissionResource());
        rule.setDataPermissionId(303L);
        rule.setRoleCode("CONFIGURED-ADMIN");
        when(rules.page(eq("current"), eq(query), eq(""), any())).thenReturn(new PageImpl<>(List.of(rule)));

        assertThat(queries.roleOptions().roles()).extracting(RoleVO::code).containsExactly("admin");
        assertThat(queries.roleOptions().administratorAll()).isTrue();
        assertThat(queries.page(query).getContent().getFirst().systemAuthorized()).isTrue();

        properties.setAdministratorAll(false);

        assertThat(queries.roleOptions().roles()).extracting(RoleVO::code).containsExactly("admin", "CONFIGURED-ADMIN");
        assertThat(queries.roleOptions().administratorAll()).isFalse();
        assertThat(queries.page(query).getContent().getFirst().systemAuthorized()).isFalse();
        assertThat(access.isSystemAuthorized("CONFIGURED-ADMIN")).isFalse();
    }
}
