package com.github.zeng.alt.security.data.jpa;

import com.github.zeng.alt.security.data.model.DataPermissionQuery;
import com.github.zeng.alt.security.data.DataPermissionTemplate;
import com.github.zeng.alt.security.data.annotation.DataColumn;
import com.github.zeng.alt.security.data.annotation.DataResource;
import com.github.zeng.alt.security.data.column.DataColumnType;
import com.querydsl.core.types.dsl.PathBuilder;
import io.vavr.control.Either;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Id;
import org.hibernate.SessionFactory;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistry;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.SharedEntityManagerCreator;

import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 通过真实 H2 查询验证权限在分页和计数之前生效。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class DataPermissionJpaTemplateTest {
    private static StandardServiceRegistry registry;
    private static SessionFactory factory;
    private EntityManager entityManager;
    private DataPermissionJpaTemplate template;

    @BeforeAll
    static void startDatabase() {
        registry = new StandardServiceRegistryBuilder()
                .applySetting("hibernate.connection.url", "jdbc:h2:mem:data_permission;DB_CLOSE_DELAY=-1")
                .applySetting("hibernate.hbm2ddl.auto", "create-drop").build();
        factory = new MetadataSources(registry).addAnnotatedClass(Account.class)
                .addAnnotatedClass(StringAccount.class).buildMetadata().buildSessionFactory();
        factory.inTransaction(session -> {
            final var account = new StringAccount();
            account.id = "owner";
            account.tenant = "t1";
            account.department = 10L;
            session.persist(account);
            session.persist(new Account(1L, "t1", 7L, 10L, "own"));
            session.persist(new Account(2L, "t1", 8L, 20L, "department"));
            session.persist(new Account(3L, "t1", 9L, 30L, "hidden"));
            session.persist(new Account(4L, "t2", 7L, 20L, "other-tenant"));
        });
    }

    @AfterAll
    static void stopDatabase() {
        factory.close();
        StandardServiceRegistryBuilder.destroy(registry);
    }

    @BeforeEach
    void setUp() {
        entityManager = SharedEntityManagerCreator.createSharedEntityManager(factory);
        template = template(new DataPermissionQuery("t1", "7", false, true, Set.of(20L)));
    }

    @Test
    void shouldFilterQuerydslBeforePaginationAndCount() {
        final var account = new PathBuilder<>(Account.class, "account");
        final var query = template.query(Account.class)
                .where(account.getString("name").ne("not-present"));
        final var page = query.page(PageRequest.of(0, 1)).get();
        assertThat(page.getContent()).extracting(a -> a.id).containsExactly(1L);
        assertThat(page.getTotalElements()).isEqualTo(2);
        assertThat(query.count().get()).isEqualTo(2);
        assertThat(query.getDetail(3L).get()).isEmpty();
        assertThat(query.getDetail(4L).get()).isEmpty();
    }

    @Test
    void compilesCustomColumnsForQuerydslAndSpecification() {
        final var secured = template(new DataPermissionQuery("t1", "7", false, true, Set.of(),
                Map.of("BUSINESS_LABEL", Set.of("hidden", "other-tenant"))));
        final var query = secured.query(Account.class);
        assertThat(query.list(Sort.by("id")).get()).extracting(account -> account.id).containsExactly(1L, 3L);
        final Specification<Account> any = (root, criteria, cb) -> cb.conjunction();
        assertThat(query.where(any).list(Sort.by("id")).get()).extracting(account -> account.id)
                .containsExactly(1L, 3L);
    }

    @Test
    void shouldIntersectSpecificationOrWithPermissionInsteadOfWideningIt() {
        final Specification<Account> anyTenant = (root, criteria, cb) -> cb.or(
                cb.equal(root.get("name"), "hidden"), cb.equal(root.get("name"), "other-tenant"));
        final var query = template.query(Account.class).where(anyTenant);
        assertThat(query.page(PageRequest.of(0, 10)).get().getTotalElements()).isZero();
        assertThat(query.exists().get()).isFalse();
    }

    @Test
    void shouldKeepAllWithinTenantAndReturnEmptyForMissingGrants() {
        final var all = template(new DataPermissionQuery("t1", "7", true, false, Set.of()));
        assertThat(all.query(Account.class).count().get()).isEqualTo(3);
        final var none = template(new DataPermissionQuery("t1", "7", false, false, Set.of()));
        assertThat(none.query(Account.class).count().get()).isZero();
    }

    @Test
    void shouldNotTurnAuthorizationFailureIntoAnUnfilteredQuery() {
        final DataPermissionTemplate denied = resource -> () -> Either.left("denied");
        final var secured = new DataPermissionJpaTemplate(entityManager, denied, new JpaTransactionManager(factory));
        assertThat(secured.query(Account.class).count().getLeft()).isEqualTo("denied");
    }

    @Test
    void shouldScopeSpecificationDetailListAndCount() {
        final Specification<Account> any = (r, q, cb) -> cb.conjunction();
        final var query = template.query(Account.class).where(any);
        assertThat(query.list(Sort.by("id")).get()).extracting(a -> a.id).containsExactly(1L, 2L);
        assertThat(query.count().get()).isEqualTo(2);
        assertThat(query.getDetail(1L).get().isDefined()).isTrue();
        assertThat(query.getDetail(3L).get()).isEmpty();
        assertThat(query.exists().get()).isTrue();
    }

    @Test
    void shouldSupportStringOwnerOnIdentifierAndRejectUnregisteredTypes() {
        final var secured = template(new DataPermissionQuery("t1", "owner", false, true, Set.of()));
        assertThat(secured.query(StringAccount.class).count().get()).isOne();
        assertThat(secured.query(StringAccount.class).getDetail("owner").get().isDefined()).isTrue();
        assertThat(template.query(StringAccount.class).count().get()).isZero();
        assertThatThrownBy(() -> template.query(String.class)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldScopeByResourceAndRejectMixedQueryBackends() {
        final var account = new PathBuilder<>(Account.class, "account");
        final Specification<Account> any = (r, q, cb) -> cb.conjunction();
        assertThat(template.query(Account.class).count().get()).isEqualTo(2);
        assertThatThrownBy(() -> template.query(Account.class).where(any).where(account.getString("name").eq("own")))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> template.query(Account.class).where(account.getString("name").eq("own")).where(any))
                .isInstanceOf(IllegalStateException.class);
        assertThat(template.query(Account.class).list(Sort.by("id")).get())
                .extracting(a -> a.id).containsExactly(1L, 2L);
        assertThat(template.query(Account.class).exists().get()).isTrue();
    }

    @Test
    void keepsNativeQueriesWorkingWhenNoResourceRequiresScope() {
        assertThat(entityManager.createNativeQuery("select count(*) from PermissionAccount", Long.class)
                .getSingleResult()).isEqualTo(4L);
        try (final var session = factory.openSession();
             final var counts = session.createNativeQuery("select count(*) from PermissionAccount", Long.class)
                     .getResultStream()) {
            assertThat(counts.toList()).containsExactly(4L);
        }
    }

    private DataPermissionJpaTemplate template(DataPermissionQuery scope) {
        return new DataPermissionJpaTemplate(
                entityManager,
                resource -> () -> Either.right(scope),
                new JpaTransactionManager(factory)
        );
    }

    @Entity
    @DataResource(value = "string_account", requireScope = false)
    static class StringAccount {
        @Id
        @DataColumn(DataColumnType.OWNER)
        String id;
        @DataColumn(DataColumnType.TENANT)
        String tenant;
        @DataColumn(DataColumnType.DEPARTMENT)
        Long department;
    }

    /**
     * 最小业务实体；不依赖 Hibernate 租户过滤，以验证显式租户条件。
     * @author zeng-alt
     * @since 0.0.1-SNAPSHOT
     */
    @Entity(name = "PermissionAccount")
    @DataResource(value = "account", requireScope = false)
    public static class Account {
        @Id
        public Long id;
        @DataColumn(DataColumnType.TENANT)
        public String tenant;
        @DataColumn(DataColumnType.OWNER)
        public Long ownerId;
        @DataColumn(DataColumnType.DEPARTMENT)
        public Long departmentId;
        @DataColumn("BUSINESS_LABEL")
        public String name;
        protected Account() {
        }
        Account(Long id, String tenant, Long ownerId, Long departmentId, String name) {
            this.id = id;
            this.tenant = tenant;
            this.ownerId = ownerId;
            this.departmentId = departmentId;
            this.name = name;
        }
    }
}
