package com.github.zeng.alt.admin.infrastructure.security;

import com.github.zeng.alt.admin.infrastructure.entity.AbacPermissionResource;
import com.github.zeng.alt.admin.infrastructure.entity.DataPermissionEntity;
import com.github.zeng.alt.admin.infrastructure.entity.DataPermissionResource;
import com.github.zeng.alt.admin.infrastructure.entity.Department;
import com.github.zeng.alt.admin.infrastructure.entity.DictData;
import com.github.zeng.alt.admin.infrastructure.entity.DictType;
import com.github.zeng.alt.admin.infrastructure.entity.HttpResource;
import com.github.zeng.alt.admin.infrastructure.entity.MenuResource;
import com.github.zeng.alt.admin.infrastructure.entity.Permission;
import com.github.zeng.alt.admin.infrastructure.entity.PolicyRule;
import com.github.zeng.alt.admin.infrastructure.entity.Role;
import com.github.zeng.alt.admin.infrastructure.entity.RolePermission;
import com.github.zeng.alt.admin.infrastructure.entity.User;
import com.github.zeng.alt.admin.infrastructure.entity.UserResource;
import com.github.zeng.alt.admin.infrastructure.entity.UserRole;
import com.github.zeng.alt.admin.infrastructure.repository.JpaUserQueryRepository;
import com.github.zeng.alt.admin.infrastructure.repository.RolePermissionRepository;
import com.github.zeng.alt.admin.infrastructure.repository.UserRepository;
import com.github.zeng.alt.admin.infrastructure.repository.UserQueryRoleResolver;
import com.github.zeng.alt.admin.query.service.UserQueryServiceImpl;
import com.github.zeng.alt.admin.query.api.dto.UserPageQuery;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import com.github.zeng.alt.admin.infrastructure.repository.UserQueryMapper;
import com.github.zeng.alt.security.data.cache.DataPermissionCache;
import com.github.zeng.alt.security.data.model.DataPermissionRule;
import com.github.zeng.alt.security.data.model.DataPermissionSubject;
import com.github.zeng.alt.storage.CacheStringOperations;
import io.vavr.control.Option;
import org.hibernate.SessionFactory;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistry;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.resource.jdbc.spi.StatementInspector;
import org.hibernate.context.spi.CurrentTenantIdentifierResolver;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 在禁用 Hibernate 字节码提供器时复现原生约束，保护用户角色加载及分页映射。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class UserNativeQueryIntegrationTest {
    private static StandardServiceRegistry registry;
    private static SessionFactory factory;

    @BeforeAll
    static void setUp() {
        registry = new StandardServiceRegistryBuilder()
                .applySetting("hibernate.connection.url", "jdbc:h2:mem:user_native_query;DB_CLOSE_DELAY=-1")
                .applySetting("hibernate.hbm2ddl.auto", "create-drop")
                .applySetting("hibernate.bytecode.provider", "none")
                .applySetting("hibernate.jpa_callbacks.enabled", false)
                .applySetting("hibernate.physical_naming_strategy",
                        "org.hibernate.boot.model.naming.CamelCaseToUnderscoresNamingStrategy")
                .applySetting("hibernate.tenant_identifier_resolver", new TenantResolver()).build();
        final var metadata = new MetadataSources(registry);
        List.of(AbacPermissionResource.class, DataPermissionEntity.class, DataPermissionResource.class,
                Department.class, DictData.class, DictType.class, HttpResource.class, MenuResource.class,
                Permission.class, PolicyRule.class, Role.class, RolePermission.class, User.class,
                UserResource.class, UserRole.class).forEach(metadata::addAnnotatedClass);
        factory = metadata.buildMetadata().buildSessionFactory();
        factory.inTransaction(session -> {
            session.createNativeMutationQuery("""
                    insert into main_user (user_id, username, password, tenant_by, is_enabled, is_deleted, created_date)
                    values (901, 'native-one', 'unused', 'master', true, false, timestamp '2026-01-02 03:04:05'),
                           (902, 'native-two', 'unused', 'master', true, false, null)
                    """).executeUpdate();
            session.createNativeMutationQuery("""
                    insert into main_role (role_id, code, name, tenant_by, is_enabled)
                    values (991, 'native-role', 'native role', 'master', true)
                    """).executeUpdate();
            session.createNativeMutationQuery("""
                    insert into main_user_role (user_role_id, user_id, role_id, tenant_by)
                    values (981, 901, 991, 'master'), (982, 902, 991, 'master')
                    """).executeUpdate();
        });
    }

    @AfterAll
    static void close() {
        factory.close();
        StandardServiceRegistryBuilder.destroy(registry);
    }

    @Test
    void shouldLoadRulesWithoutAnAlreadyManagedPermissionOrRuntimeProxy() {
        final var catalog = mock(SecurityOperationCatalog.class);
        final var permission = new DataPermissionResource();
        permission.setPermissionId(971L);
        permission.setResourceCode("user");
        when(catalog.findPermission(SecurityOperationKind.DATA, "admin", "user"))
                .thenReturn(Option.of(permission));
        final var grants = mock(RolePermissionRepository.class);
        final var roles = Set.of("native-role");
        when(grants.listGrantedRoles("master", 971L, roles)).thenReturn(roles);
        final var cache = new DataPermissionCache(mock(CacheStringOperations.class), Duration.ofMinutes(1));
        final var subject = new DataPermissionSubject("master", "901", Option.none(), roles, false);
        factory.inTransaction(session -> {
            session.createNativeMutationQuery("""
                    insert into main_permission
                        (permission_id, resource_type, tenant_by, is_enabled, is_deleted, requires_policy)
                    values (971, 'DATA', 'master', true, false, false)
                    """).executeUpdate();
            session.createNativeMutationQuery("""
                    insert into main_data_permission
                        (data_permission_id, permission_id, role_code, scope_type, tenant_by, is_enabled)
                    values (972, 971, 'native-role', 'DEPT', 'master', true)
                    """).executeUpdate();
            final var loader = new JpaDataPermissionPolicyLoader(session, catalog, grants, cache);
            assertThat(loader.listForService("admin", "user", subject).get())
                    .containsExactly(new DataPermissionRule("DEPT", Set.of()));
        });
    }

    @Test
    void shouldLoadAuthenticationRolesWithoutRuntimeProxyGeneration() {
        try (final var session = factory.withOptions().tenantIdentifier("master").openSession()) {
            final var repository = new JpaRepositoryFactory(session).getRepository(UserRepository.class);
            final var user = repository.findByUsername("native-one").orElseThrow();
            assertThat(user.getUserRoles()).extracting(relation -> relation.getRole().getCode())
                    .containsExactly("native-role");
            session.clear();
            assertThat(repository.findById(901L).get().getUserRoles())
                    .extracting(relation -> relation.getRole().getCode()).containsExactly("native-role");
        }
    }

    @Test
    void shouldMapPaginatedPeerRolesWithoutRuntimeProxies() {
        final List<String> statements = new ArrayList<>();
        final StatementInspector inspector = sql -> {
            statements.add(sql);
            return sql;
        };
        try (final var session = factory.withOptions().tenantIdentifier("master").statementInspector(inspector).openSession()) {
            TenantContextHolder.setTenantId("master");
            final var repository = new JpaRepositoryFactory(session).getRepository(UserRepository.class);
            final var mapper = Mappers.getMapper(UserQueryMapper.class);
            final var queries = new JpaUserQueryRepository(repository, mapper,
                    session, new UserQueryRoleResolver(session, mapper));
            final var service = new UserQueryServiceImpl(queries);
            final var query = new UserPageQuery();
            query.setPageSize(2);
            final var page = service.page(query);
            assertThat(page.getTotalElements()).isEqualTo(2);
            assertThat(page.getContent()).extracting(user -> user.getCreatedDate())
                    .containsExactlyInAnyOrder(LocalDateTime.of(2026, 1, 2, 3, 4, 5), null);
            assertThat(page.getContent()).hasSize(2).allSatisfy(user ->
                    assertThat(user.getUserRoles()).extracting(relation -> relation.getRole().getCode())
                            .containsExactly("native-role"));
            assertThat(statements.stream().filter(sql -> sql.contains("main_user_role")).toList())
                    .singleElement().satisfies(sql -> assertThat(sql).contains(" in ("));
        } finally {
            TenantContextHolder.clear();
        }
    }

    /**
     * 显式租户测试上下文。
     * @author zeng-alt
     * @since 0.0.1-SNAPSHOT
     */
    private static class TenantResolver implements CurrentTenantIdentifierResolver<String> {
        @Override
        public String resolveCurrentTenantIdentifier() {
            return "master";
        }
        @Override
        public boolean validateExistingCurrentSessions() {
            return true;
        }
    }
}
