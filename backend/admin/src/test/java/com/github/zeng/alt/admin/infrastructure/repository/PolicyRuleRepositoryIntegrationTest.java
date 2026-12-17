package com.github.zeng.alt.admin.infrastructure.repository;

import com.github.zeng.alt.admin.domain.port.query.AbacWorkbenchPolicyVO;
import com.github.zeng.alt.admin.infrastructure.entity.AbacPermissionResource;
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
import com.github.zeng.alt.admin.infrastructure.security.AbacPolicyMapper;
import com.github.zeng.alt.admin.infrastructure.security.JpaAbacWorkbenchRepository;
import com.github.zeng.alt.admin.infrastructure.security.SecurityOperationCatalog;
import com.github.zeng.alt.security.abac.method.AbacMethodResolver;
import org.hibernate.SessionFactory;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistry;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.context.spi.CurrentTenantIdentifierResolver;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 在 H2 上验证 ABAC 方法规则的租户过滤、独立编码及软删除。
 * 禁用与查询无关的实体回调，避免启动 Redis 等外部基础设施。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class PolicyRuleRepositoryIntegrationTest {
    private static StandardServiceRegistry registry;
    private static SessionFactory factory;

    @BeforeAll
    static void setUp() {
        registry = new StandardServiceRegistryBuilder()
                .applySetting("hibernate.connection.url", "jdbc:h2:mem:abac_policy_repository;DB_CLOSE_DELAY=-1")
                .applySetting("hibernate.connection.driver_class", "org.h2.Driver")
                .applySetting("hibernate.hbm2ddl.auto", "create-drop")
                .applySetting("hibernate.jpa_callbacks.enabled", false)
                .applySetting("hibernate.physical_naming_strategy",
                        "org.hibernate.boot.model.naming.CamelCaseToUnderscoresNamingStrategy")
                .applySetting("hibernate.tenant_identifier_resolver", new RootTenantResolver())
                .build();
        final var metadata = new MetadataSources(registry);
        List.of(AbacPermissionResource.class, DataPermissionResource.class, Department.class, DictData.class, DictType.class, HttpResource.class,
                MenuResource.class, Permission.class, PolicyRule.class, Role.class, RolePermission.class,
                User.class, UserResource.class, UserRole.class).forEach(metadata::addAnnotatedClass);
        factory = metadata.buildMetadata().buildSessionFactory();
        factory.inTransaction(session -> {
            session.createNativeMutationQuery("""
                    insert into main_permission
                        (permission_id, resource_type, service_id, code, name, tenant_by, is_enabled, is_deleted, requires_policy)
                    values (1, 'ABAC', 'admin', 'user:update', '编辑用户', 't001', true, false, false),
                           (2, 'ABAC', 'admin', 'user:update', '编辑用户', 't002', true, false, false),
                           (3, 'HTTP', '', 'user:update', '编辑用户', 't001', true, false, false),
                           (4, 'ABAC', 'admin', 'user:info', '查看用户', 't001', true, false, false),
                           (5, 'ABAC', 'workflow', 'user:update', '编辑用户', 't001', true, false, false),
                           (6, 'ABAC', 'archived', 'user:update', '编辑用户', 't001', false, false, false),
                           (7, 'ABAC', '', 'user:update', '编辑用户', 't001', true, false, false),
                           (8, 'ABAC', 'admin', 'policy:sort', '策略排序', 't001', true, false, false)
                    """).executeUpdate();
            session.createNativeMutationQuery("""
                    insert into main_policy_rule
                        (policy_rule_id, permission_id, tenant_by, condition, is_pre_auth, is_deleted)
                    values (11, 1, 't001', 'true', true, false),
                           (12, 2, 't002', 'false', true, false),
                           (13, 1, 't001', 'false', true, true),
                           (14, 3, 't001', 'false', true, false),
                           (15, 4, 't001', 'true', true, false),
                           (16, 5, 't001', 'false', true, false),
                           (17, 1, 't001', 'returnObject != null', false, false),
                           (21, 8, 't001', 'true', true, false),
                           (22, 8, 't001', 'returnObject != null', false, false),
                           (23, 8, 't001', 'true', true, false),
                           (24, 8, 't001', 'returnObject == null', null, false)
                    """).executeUpdate();
        });
    }

    @AfterAll
    static void close() {
        if (factory != null) {
            factory.close();
        }
        if (registry != null) {
            StandardServiceRegistryBuilder.destroy(registry);
        }
    }

    @Test
    void shouldFilterTenantAndIgnoreDeletedOrUnboundRulesInRootSession() throws ReflectiveOperationException {
        assertThat(list("t001", "user:update")).extracting(PolicyRule::getPolicyRuleId).containsExactly(11L, 17L);
        assertThat(list("t002", "user:update")).extracting(PolicyRule::getPolicyRuleId).containsExactly(12L);
    }

    @Test
    void shouldLoadOperationPoliciesIndependentlyOfHttpPermissions() throws ReflectiveOperationException {
        assertThat(list("t001", "user:update")).extracting(PolicyRule::getPolicyRuleId).containsExactly(11L, 17L);
        assertThat(list("t001", "user:info")).extracting(PolicyRule::getPolicyRuleId).containsExactly(15L);
    }

    @Test
    void pagesSameNamePermissionsAcrossServicesWithinTenant() {
        try (final var session = factory.openSession()) {
            final var repository = new JpaRepositoryFactory(session).getRepository(BusinessPermissionRepository.class);
            final var page = repository.pageAbacOperations("t001", "", "编辑用户", PageRequest.of(1, 1));
            assertThat(page.getTotalElements()).isEqualTo(2);
            assertThat(page.getContent()).extracting("serviceId", "code").containsExactly(tuple("workflow", "user:update"));
            assertThat(repository.pageAbacOperations("t001", "admin", "date", PageRequest.of(0, 10)).getContent())
                    .extracting("serviceId", "code").containsExactly(tuple("admin", "user:update"));
            assertThat(repository.listAbacOperationServices("t001")).containsExactly("admin", "workflow");
        }
    }

    @Test
    void pagesPoliciesAndFindsDetailsForTheSelectedPermissionOnly() {
        try (final var session = factory.openSession()) {
            final var repository = new JpaRepositoryFactory(session).getRepository(PolicyRuleRepository.class);
            final var page = workbench(repository).pagePolicies("t001", 1L, null, "", PageRequest.of(1, 1));
            assertThat(page.getTotalElements()).isEqualTo(2);
            assertThat(page.getContent()).extracting(AbacWorkbenchPolicyVO::id).containsExactly("11");
            assertThat(repository.pageWorkbench("t001", 1L, false, "returnobject", PageRequest.of(0, 5)).getContent())
                    .extracting(PolicyRule::getPolicyRuleId).containsExactly(17L);
            assertThat(repository.pageWorkbench("t001", 5L, true, "16", PageRequest.of(0, 5)).getContent())
                    .extracting(PolicyRule::getPolicyRuleId).containsExactly(16L);
            assertThat(repository.findWorkbenchPolicy("t001", 1L, 16L).isEmpty()).isTrue();
            assertThat(repository.findWorkbenchPolicy("t002", 1L, 17L).isEmpty()).isTrue();
            assertThat(repository.findWorkbenchPolicy("t001", 1L, 17L).get().getPolicyRuleId()).isEqualTo(17L);
        }
    }

    @Test
    void sortsPoliciesBeforePagingAndGroupsLegacyNullsWithPostAuthorization() {
        try (final var session = factory.openSession()) {
            final var repository = new JpaRepositoryFactory(session).getRepository(PolicyRuleRepository.class);
            final var workbench = workbench(repository);
            final var idAscending = Sort.by("id");
            assertThat(workbench.pagePolicies("t001", 8L, null, "", PageRequest.of(1, 1, idAscending)).getContent())
                    .extracting(AbacWorkbenchPolicyVO::id).containsExactly("22");

            final var postFirst = Sort.by("preAuth");
            final var firstPage = workbench.pagePolicies("t001", 8L, null, "", PageRequest.of(0, 2, postFirst));
            assertThat(firstPage.getTotalElements()).isEqualTo(4);
            assertThat(firstPage.getContent()).extracting(AbacWorkbenchPolicyVO::id).containsExactly("24", "22");
            assertThat(workbench.pagePolicies("t001", 8L, false, "returnobject",
                            PageRequest.of(0, 2, postFirst.descending())).getContent())
                    .extracting(AbacWorkbenchPolicyVO::id).containsExactly("24", "22");
        }
    }

    private JpaAbacWorkbenchRepository workbench(PolicyRuleRepository repository) {
        final var catalog = mock(SecurityOperationCatalog.class);
        when(catalog.serviceId()).thenReturn("editor");
        return new JpaAbacWorkbenchRepository(repository, Mappers.getMapper(AbacPolicyMapper.class),
                catalog, mock(AbacMethodResolver.class));
    }

    private List<PolicyRule> list(String tenant, String permission) throws ReflectiveOperationException {
        final String jpql = PolicyRuleRepository.class.getMethod("listByPermission", String.class, String.class, String.class)
                .getAnnotation(Query.class).value();
        try (final var session = factory.openSession()) {
            return session.createQuery(jpql, PolicyRule.class)
                    .setParameter("tenant", tenant).setParameter("service", "admin").setParameter("code", permission).getResultList();
        }
    }

    static class RootTenantResolver implements CurrentTenantIdentifierResolver<String> {
        @Override
        public String resolveCurrentTenantIdentifier() {
            return "master";
        }

        @Override
        public boolean validateExistingCurrentSessions() {
            return true;
        }

        @Override
        public boolean isRoot(String tenant) {
            return "master".equals(tenant);
        }
    }
}
