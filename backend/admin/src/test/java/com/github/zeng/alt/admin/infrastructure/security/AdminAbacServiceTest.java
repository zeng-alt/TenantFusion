package com.github.zeng.alt.admin.infrastructure.security;

import com.github.zeng.alt.admin.domain.port.security.AbacUserDto;
import com.github.zeng.alt.admin.infrastructure.repository.RolePermissionRepository;
import com.github.zeng.alt.security.abac.client.cache.AbacAuthorizationCache;
import com.github.zeng.alt.security.abac.method.AbacSubject;
import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.security.core.properties.SecurityProperties;
import com.github.zeng.alt.storage.GuavaCacheStringOperations;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import io.vavr.control.Either;
import io.vavr.control.Option;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.Duration;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 认证主体快照与 ABAC 方法授权的测试。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class AdminAbacServiceTest {
    private final SecurityProperties properties = new SecurityProperties();
    private final RolePermissionRepository operationGrants = mock(RolePermissionRepository.class);
    private final SecurityOperationCatalog catalog = mock(SecurityOperationCatalog.class);
    private AdminAbacService service;
    private SecuritySubjectResolver subjects;
    private Authentication authentication;

    @BeforeEach
    void setUp() {
        TenantContextHolder.setTenantId("t001");
        authentication = authentication("7");
        UserContextHolder.setAuthentication(authentication);
        final var cache = new AbacAuthorizationCache(new GuavaCacheStringOperations(), Duration.ofMinutes(5));
        subjects = new SecuritySubjectResolver(properties);
        service = new AdminAbacService(subjects, operationGrants, catalog, cache);
        when(catalog.serviceId()).thenReturn("admin-application");
        when(catalog.isAbacEnabled("t001", "user:update")).thenReturn(true);
    }

    @AfterEach
    void cleanContext() {
        UserContextHolder.clear();
        TenantContextHolder.clear();
    }

    @Test
    void shouldRejectMismatchedTenantBeforeQuerying() {
        TenantContextHolder.setTenantId("t002");
        assertThat(service.resolve("user:update").isLeft()).isTrue();
        verifyNoInteractions(catalog, operationGrants);
    }

    @Test
    void adminSubjectIsResolvedForMethodAuthorization() {
        UserContextHolder.setAuthentication(authentication("1"));
        assertThat(service.resolve("user:update").get().attributes()).containsEntry("deptId", 10L);
        verifyNoInteractions(operationGrants);
    }

    @Test
    void switchedAdminUsesHomeIdentityAndTargetPolicies() {
        properties.getAdmin().setTenant("t001");
        final Authentication admin = authentication("1");
        final var principal = (SecurityUser) admin.getPrincipal();
        principal.setIdentityDepartment(10L);
        principal.setActiveTenant("t002");
        UserContextHolder.setAuthentication(admin);
        TenantContextHolder.setTenantId("t002");
        when(catalog.isAbacEnabled("t002", "user:update")).thenReturn(true);

        final AbacSubject subject = service.resolve("user:update").get();

        assertThat(subject.tenant()).isEqualTo("t002");
        assertThat(subject.attributes()).containsEntry("tenant", "t001").containsEntry("deptId", 10L);
        verifyNoInteractions(operationGrants);
    }

    @Test
    void shouldResolveTrustedSubjectWithIndependentMethodGrant() {
        final var operation = mock(RolePermissionRepository.MethodOperation.class);
        when(operation.getRoleCode()).thenReturn("operator");
        when(operation.getPermissionCode()).thenReturn("user:update");
        when(operationGrants.listMethodOperations("t001", "admin-application", Set.of("operator")))
                .thenReturn(List.of(operation));
        final Either<String, AbacSubject> subject = service.resolve("user:update");
        assertThat(subject.isRight()).isTrue();
        assertThat(subject.get().tenant()).isEqualTo("t001");
        assertThat(subject.get().attributes().get("deptId")).isEqualTo(10L);
    }

    @Test
    void shouldRejectMethodWithoutAnOperationGrant() {
        assertThat(service.resolve("user:update").getLeft()).isEqualTo("没有方法执行权限");
    }

    @Test
    void shouldRejectAdminWhenMethodDefinitionIsDisabled() {
        UserContextHolder.setAuthentication(authentication("1"));
        when(catalog.isAbacEnabled("t001", "user:update")).thenReturn(false);
        assertThat(service.resolve("user:update").getLeft()).isEqualTo("未声明该 ABAC 方法权限");
        verifyNoInteractions(operationGrants);
    }

    @Test
    void shouldValidatePrincipalWithoutLoadingPermissionsOrAttributes() {
        assertThat(subjects.getAuthenticatedUser(authentication).get().getId()).isEqualTo("7");
        verifyNoInteractions(catalog, operationGrants);
    }

    @Test
    void shouldResolvePrincipalFromTheAuthenticatedSnapshot() {
        final SecurityUser user = (SecurityUser) authentication.getPrincipal();
        user.setIdentityDepartment(19L);

        assertThat(subjects.resolvePrincipal().get()).isEqualTo(new AbacUserDto(7L, "t001", Option.of(19L), true));
        verifyNoInteractions(catalog, operationGrants);
    }

    @Test
    void shouldDistinguishNoDepartmentFromAnUnloadedSnapshot() {
        final var user = SecurityUser.builder().id("7").username("user7").tenant("t001").build();
        UserContextHolder.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities()));

        assertThat(subjects.resolvePrincipal().getLeft()).isEqualTo("当前认证上下文缺少用户属性");

        user.setIdentityDepartment(null);
        assertThat(subjects.resolvePrincipal().get().deptId()).isEqualTo(Option.none());
        verifyNoInteractions(catalog, operationGrants);
    }

    @Test
    void shouldRejectPrincipalFromAnotherTenant() {
        TenantContextHolder.setTenantId("t002");
        assertThat(subjects.getAuthenticatedUser(authentication).getLeft()).isEqualTo("认证租户与当前数据租户不一致");
        verifyNoInteractions(catalog, operationGrants);
    }

    @Test
    void shouldRejectDisabledPrincipal() {
        final var user = (SecurityUser) authentication.getPrincipal();
        user.setEnabled(false);
        assertThat(subjects.getAuthenticatedUser(authentication).getLeft()).isEqualTo("当前用户未登录或已禁用");
        verifyNoInteractions(catalog, operationGrants);
    }

    private Authentication authentication(String id) {
        return authentication(id, "operator");
    }

    private Authentication authentication(String id, String roleCode) {
        final var role = new SimpleGrantedAuthority(roleCode);
        final var user = SecurityUser.builder().id(id).username("user" + id).tenant("t001")
                .roles(role).currentRole(role).build();
        user.setIdentityDepartment(10L);
        return UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities());
    }
}
