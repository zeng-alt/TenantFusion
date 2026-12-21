package com.github.zeng.alt.admin.infrastructure.entity;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Example;
import org.springframework.data.jpa.repository.support.SimpleJpaRepository;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证 Admin 实体的首次持久化默认值和按样例查询行为。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class AdminEntityTest {
    private static SessionFactory factory;
    private Session session;

    @BeforeAll
    static void configureHibernate() {
        factory = AdminJpaTestHelper.h2("admin_defaults;MODE=PostgreSQL")
                .setProperty("jakarta.persistence.validation.mode", "none")
                .buildSessionFactory();
    }

    @AfterAll
    static void close() {
        if (factory != null) {
            factory.close();
        }
    }

    @BeforeEach
    void begin() {
        session = factory.withOptions().tenantIdentifier((Object) "demo").openSession();
        session.beginTransaction();
    }

    @AfterEach
    void rollback() {
        try (var current = session) {
            current.getTransaction().rollback();
        }
    }

    @Test
    void departmentExampleOnlyFiltersByExplicitStatus() {
        final var active = new Department();
        active.setDeptName("财务部");
        final var inactive = new Department();
        inactive.setDeptName("财务部");
        inactive.setEnabled(false);
        session.persist(active);
        session.persist(inactive);
        session.flush();
        session.clear();

        final var departments = new SimpleJpaRepository<>(Department.class, session);
        final var probe = new Department();
        probe.setDeptName("财务部");
        assertThat(departments.findAll(Example.of(probe))).extracting(Department::getEnabled)
                .containsExactlyInAnyOrder(true, false);
        probe.setEnabled(false);
        assertThat(departments.findAll(Example.of(probe))).extracting(Department::getId)
                .containsExactly(inactive.getId());
    }

    @Test
    void appliesDefaultsOnlyOnInsertAndPreservesExplicitValues() {
        final var user = new User();
        final var role = new Role();
        final var grant = new UserResource();
        final var type = new DictType();
        final var entry = new DictData();
        final var policy = new PolicyRule();
        assertThat(user).extracting("enabled", "deleted").containsOnlyNulls();
        assertThat(role.getEnabled()).isNull();
        assertThat(grant.getDeleted()).isNull();
        assertThat(type.getIsDefault()).isNull();
        assertThat(entry).extracting("isDefault", "enabled").containsOnlyNulls();
        assertThat(policy).extracting("preAuth", "deleted").containsOnlyNulls();

        List.of(user, role, grant, type, entry, policy).forEach(session::persist);
        assertThat(user).extracting("enabled", "deleted").containsExactly(true, false);
        assertThat(role.getEnabled()).isTrue();
        assertThat(grant.getDeleted()).isFalse();
        assertThat(type.getIsDefault()).isFalse();
        assertThat(entry).extracting("isDefault", "enabled").containsExactly(false, true);
        assertThat(policy).extracting("preAuth", "deleted").containsExactly(true, false);
        session.flush();
        entry.setEnabled(null);
        session.flush();
        session.clear();
        assertThat(session.find(DictData.class, entry.getId()).getEnabled()).isNull();
    }

    @Test
    void runsBothPermissionAndSubtypeCallbacks() {
        final var menu = new MenuResource();
        menu.setCode("menu");
        final var permission = new DataPermissionResource();
        permission.setCode("scope");
        permission.setEnabled(false);
        final var rule = new DataPermissionEntity();
        rule.setScope("SELF");
        assertThat(menu).extracting("show", "enabled", "deleted").containsOnlyNulls();
        assertThat(permission.getRequiresPolicy()).isNull();
        assertThat(rule.getEnabled()).isNull();

        session.persist(menu);
        session.persist(permission);
        session.persist(rule);
        assertThat(menu).extracting("show", "enabled", "deleted").containsExactly(true, true, false);
        assertThat(permission).extracting("requiresPolicy", "enabled", "deleted")
                .containsExactly(false, false, false);
        assertThat(rule.getEnabled()).isTrue();
        session.flush();
        session.clear();
        assertThat(session.find(MenuResource.class, menu.getId()).getShow()).isTrue();
        assertThat(session.find(DataPermissionResource.class, permission.getId()).getEnabled()).isFalse();
    }
}
