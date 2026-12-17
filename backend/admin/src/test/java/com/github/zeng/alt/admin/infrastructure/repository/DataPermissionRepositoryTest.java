package com.github.zeng.alt.admin.infrastructure.repository;

import com.github.zeng.alt.admin.infrastructure.entity.AbacPermissionResource;
import com.github.zeng.alt.admin.infrastructure.entity.DataPermissionEntity;
import com.github.zeng.alt.admin.infrastructure.entity.DataPermissionResource;
import com.github.zeng.alt.admin.infrastructure.entity.Department;
import com.github.zeng.alt.admin.infrastructure.entity.DictData;
import com.github.zeng.alt.admin.infrastructure.entity.DictType;
import com.github.zeng.alt.admin.infrastructure.entity.Permission;
import com.github.zeng.alt.admin.infrastructure.entity.Role;
import com.github.zeng.alt.admin.infrastructure.entity.RolePermission;
import com.github.zeng.alt.admin.infrastructure.entity.User;
import com.github.zeng.alt.admin.infrastructure.entity.UserResource;
import com.github.zeng.alt.admin.infrastructure.entity.UserRole;
import com.github.zeng.alt.admin.domain.port.query.DataPermissionPageQuery;
import com.github.zeng.alt.admin.domain.port.query.DataPermissionRoleOptionsVO.RoleVO;
import org.hibernate.SessionFactory;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistry;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/**
 * 在真实仓储查询中验证权限目录、同名权限和角色检索。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class DataPermissionRepositoryTest {
    private static StandardServiceRegistry registry;
    private static SessionFactory factory;

    @BeforeAll
    static void setUp() {
        registry = new StandardServiceRegistryBuilder()
                .applySetting("hibernate.connection.url", "jdbc:h2:mem:data_permission_workbench;MODE=PostgreSQL")
                .applySetting("hibernate.connection.driver_class", "org.h2.Driver")
                .applySetting("hibernate.hbm2ddl.auto", "create-drop")
                .applySetting("hibernate.jpa_callbacks.enabled", false)
                .applySetting("hibernate.tenant_identifier_resolver", new PolicyRuleRepositoryIntegrationTest.RootTenantResolver())
                .applySetting("hibernate.physical_naming_strategy",
                        "org.hibernate.boot.model.naming.CamelCaseToUnderscoresNamingStrategy")
                .build();
        final var metadata = new MetadataSources(registry);
        List.of(AbacPermissionResource.class, DataPermissionEntity.class, DataPermissionResource.class, Department.class, DictData.class,
                DictType.class, Permission.class, Role.class, RolePermission.class, User.class, UserResource.class, UserRole.class)
                .forEach(metadata::addAnnotatedClass);
        factory = metadata.buildMetadata().buildSessionFactory();
        try (final var session = factory.openSession()) {
            final var transaction = session.beginTransaction();
            session.createNativeMutationQuery("""
                    insert into main_permission (permission_id, resource_type, code, name, service_id, resource_code,
                        tenant_by, is_enabled, is_deleted, requires_policy)
                    values (101, 'DATA', 'user', '用户列表', 'admin', 'user', 'current', true, false, false),
                           (102, 'DATA', 'user-group', '用户列表', 'admin', 'user-group', 'current', true, false, false),
                           (103, 'DATA', 'user', '用户列表', 'workflow', 'user', 'current', true, false, false),
                           (104, 'DATA', 'retired', '旧版权限', 'legacy', 'retired', 'current', false, false, false),
                           (106, 'DATA', 'user:list', '用户列表', 'old', 'user', 'current', false, false, false),
                           (105, 'DATA', 'user', '用户列表', 'foreign', 'user', 'other', true, false, false)
                    """).executeUpdate();
            session.createNativeMutationQuery("""
                    insert into main_role (role_id, code, name, tenant_by, is_enabled)
                    values (201, 'operator', '部门主管', 'current', true),
                           (202, 'viewer', '普通成员', 'current', true),
                           (203, 'viewer', '外租户主管', 'other', true),
                           (204, 'inactive', '已停用角色', 'current', false),
                           (205, 'other-role', '外租户角色', 'other', true)
                    """).executeUpdate();
            session.createNativeMutationQuery("""
                    insert into main_data_permission
                        (data_permission_id, permission_id, role_code, scope_type, tenant_by, is_enabled)
                    values (301, 101, 'operator', 'DEPT', 'current', true),
                           (302, 103, 'operator', 'DEPT_SET', 'current', true),
                           (303, 101, 'viewer', 'SELF', 'current', true),
                           (304, 106, 'operator', 'ALL', 'current', false)
                    """).executeUpdate();
            session.createNativeMutationQuery("""
                    insert into main_data_permission_department (data_permission_id, dept_id)
                    values (302, 41), (302, 42)
                    """).executeUpdate();
            transaction.commit();
        }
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
    void pagesSameNamePermissionsAndRanksExactCodesFirst() {
        try (final var session = factory.openSession()) {
            final var repository = new JpaRepositoryFactory(session).getRepository(BusinessPermissionRepository.class);
            final var byName = repository.pageDataOperations("current", "", "用户列表", PageRequest.of(1, 2));
            assertThat(byName.getTotalElements()).isEqualTo(3);
            assertThat(byName.getContent()).extracting("serviceId", "code").containsExactly(tuple("workflow", "user"));
            final var byCode = repository.pageDataOperations("current", "admin", "user", PageRequest.of(0, 10));
            assertThat(byCode.getContent()).extracting("code").containsExactly("user", "user-group");
            final var exactBeforePrefix = repository.pageDataOperations("current", "", "user", PageRequest.of(0, 10));
            assertThat(exactBeforePrefix.getContent()).extracting("serviceId", "code").containsExactly(
                    tuple("admin", "user"), tuple("workflow", "user"), tuple("admin", "user-group"));
            assertThat(repository.listDataOperationServices("current")).containsExactly("admin", "legacy", "workflow");
            assertThat(repository.pageDataOperations("current", "legacy", "", PageRequest.of(0, 10)).getContent())
                    .extracting("enabled").containsExactly(false);
        }
    }

    @Test
    void loadsOnlyCurrentPageRulesWithDepartmentsInTheSameQuery() {
        try (final var session = factory.openSession()) {
            final var repository = new JpaRepositoryFactory(session).getRepository(DataPermissionRepository.class);
            final var rules = repository.listByPermissionIds("current", List.of(103L, 106L));
            session.clear();
            assertThat(rules).singleElement().satisfies(rule -> {
                assertThat(rule.getDataPermissionId()).isEqualTo(302L);
                assertThat(rule.getDepartmentIds()).containsExactlyInAnyOrder(41L, 42L);
            });
            assertThat(repository.listByPermissionIds("other", List.of(101L, 103L))).isEmpty();
            assertThat(repository.listByPermissionIds("current", List.of(101L)))
                    .extracting(DataPermissionEntity::getRoleCode).containsExactlyInAnyOrder("operator", "viewer");
        }
    }

    @Test
    void excludesArchivedMethodRulesFromTheWorkbenchAndEdits() {
        try (final var session = factory.openSession()) {
            final var repository = new JpaRepositoryFactory(session).getRepository(DataPermissionRepository.class);
            final var page = repository.page("current", new DataPermissionPageQuery(), "", PageRequest.of(0, 10));
            assertThat(page.getContent()).extracting("dataPermissionId").containsExactlyInAnyOrder(301L, 302L, 303L);
            assertThat(repository.findBusinessRule(304L, "current").isEmpty()).isTrue();
        }
    }

    @Test
    void filtersRulesByExactServiceAndRoleNameWithinTheCurrentTenant() {
        try (final var session = factory.openSession()) {
            final var repository = new JpaRepositoryFactory(session).getRepository(DataPermissionRepository.class);
            final var query = new DataPermissionPageQuery();
            query.setResource("user");
            query.setServiceId("admin");
            query.setRoleKeyword("主管");
            query.setPageSize(10);
            assertThat(repository.page("current", query, "主管", PageRequest.of(0, 10)).getContent())
                    .extracting(DataPermissionEntity::getDataPermissionId).containsExactly(301L);
            assertThat(repository.page("current", query, "viewer", PageRequest.of(0, 10)).getContent())
                    .extracting(DataPermissionEntity::getDataPermissionId).containsExactly(303L);
        }
    }

    @Test
    void checksRuleConflictsAgainstTheLockedPermissionDefinition() {
        try (final var session = factory.openSession()) {
            final var transaction = session.beginTransaction();
            final var repositories = new JpaRepositoryFactory(session);
            final var permissions = repositories.getRepository(BusinessPermissionRepository.class);
            final var rules = repositories.getRepository(DataPermissionRepository.class);
            final Long admin = permissions.findDataPermissionForUpdate("current", "admin", "user").get().getId();
            final Long workflow = permissions.findDataPermissionForUpdate("current", "workflow", "user").get().getId();

            assertThat(rules.existsOtherRule("current", admin, "operator", null)).isTrue();
            assertThat(rules.existsOtherRule("current", admin, "operator", 301L)).isFalse();
            assertThat(rules.existsOtherRule("current", workflow, "operator", 301L)).isTrue();
            assertThat(rules.existsOtherRule("current", workflow, "viewer", null)).isFalse();
            transaction.commit();
        }
    }

    @Test
    void onlyListsEnabledRoleOptionsFromTheCurrentTenant() {
        try (final var session = factory.openSession()) {
            final var repository = new JpaRepositoryFactory(session).getRepository(RoleRepository.class);
            assertThat(repository.findOptionsByTenantByAndEnabledTrueOrderByRoleSortAscCodeAsc("current"))
                    .extracting(RoleVO::code, RoleVO::name)
                    .containsExactly(tuple("operator", "部门主管"), tuple("viewer", "普通成员"));
        }
    }
}
