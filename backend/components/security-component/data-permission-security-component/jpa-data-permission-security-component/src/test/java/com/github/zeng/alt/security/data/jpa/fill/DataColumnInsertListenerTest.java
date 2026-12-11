package com.github.zeng.alt.security.data.jpa.fill;

import com.github.zeng.alt.api.tenant.TenantAuditable;
import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.security.api.UserContextHolder;
import com.github.zeng.alt.security.data.annotation.DataColumn;
import com.github.zeng.alt.security.data.column.DataColumnFillContext;
import com.github.zeng.alt.security.data.column.DataColumnType;
import com.github.zeng.alt.security.data.spi.DataColumnValueResolver;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import io.vavr.control.Option;
import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Id;
import jakarta.persistence.Transient;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 用真实 JPA 插入验证默认和业务字段解析器。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class DataColumnInsertListenerTest {
    private static final String WAREHOUSE = "WAREHOUSE";
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(DataSourceAutoConfiguration.class,
                    HibernateJpaAutoConfiguration.class, DataColumnFillAutoConfiguration.class))
            .withUserConfiguration(FillConfiguration.class)
            .withPropertyValues("spring.datasource.url=jdbc:h2:mem:column_fill_" + UUID.randomUUID(),
                    "spring.jpa.hibernate.ddl-auto=create-drop");

    @AfterEach
    void clearContext() {
        UserContextHolder.clear();
        TenantContextHolder.clear();
    }

    @Test
    void fillsOnlyMissingInsertValuesFromTheMatchingTenant() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            final var factory = context.getBean(EntityManagerFactory.class);
            login();
            try (var manager = factory.createEntityManager()) {
                manager.getTransaction().begin();
                manager.persist(new Entry(1L, "master", null, null));
                manager.persist(new Entry(2L, "master", 80L, 90L));
                manager.persist(new Entry(3L, "other", null, null));
                manager.getTransaction().commit();
                manager.clear();

                assertThat(manager.find(Entry.class, 1L).departmentId).isEqualTo(31L);
                assertThat(manager.find(Entry.class, 1L).getWarehouseId()).isEqualTo(1031L);
                assertThat(manager.find(Entry.class, 2L).departmentId).isEqualTo(80L);
                assertThat(manager.find(Entry.class, 2L).getWarehouseId()).isEqualTo(90L);
                assertThat(manager.find(Entry.class, 3L).departmentId).isNull();
                assertThat(manager.find(Entry.class, 3L).getWarehouseId()).isNull();
            }
        });
    }

    @Test
    void leavesMissingValuesEmptyOnAnonymousInsertAndAuthenticatedUpdate() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            final var factory = context.getBean(EntityManagerFactory.class);
            try (var manager = factory.createEntityManager()) {
                manager.getTransaction().begin();
                manager.persist(new Entry(1L, "master", null, null));
                manager.getTransaction().commit();
                manager.clear();
                login();
                manager.getTransaction().begin();
                manager.find(Entry.class, 1L).label = "updated";
                manager.getTransaction().commit();
                manager.clear();

                final var updated = manager.find(Entry.class, 1L);
                assertThat(updated.label).isEqualTo("updated");
                assertThat(updated.departmentId).isNull();
                assertThat(updated.getWarehouseId()).isNull();
            }
        });
    }

    private void login() {
        final var user = SecurityUser.builder().id("7").username("reader").tenant("master").build();
        user.setIdentityDepartment(31L);
        UserContextHolder.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities()));
        TenantContextHolder.setTenantId("master");
    }

    @Configuration(proxyBeanMethods = false)
    @EntityScan(basePackageClasses = DataColumnInsertListenerTest.class)
    static class FillConfiguration {
        @Bean
        DataColumnValueResolver<Long> warehouseValueResolver() {
            return new DataColumnValueResolver<>() {
                @Override
                public String columnType() {
                    return WAREHOUSE;
                }

                @Override
                public Option<Long> resolve(DataColumnFillContext context) {
                    return context.departmentId().map(department -> department + 1000);
                }
            };
        }
    }

    @Entity
    @EntityListeners(DataColumnInsertListener.class)
    static class Entry implements TenantAuditable {
        @Id
        private Long id;
        private String tenantBy;
        private String label;
        @DataColumn(value = DataColumnType.DEPARTMENT, fillOnInsert = true)
        private Long departmentId;
        @Transient
        private Long warehouseId;

        protected Entry() {
        }

        Entry(Long id, String tenantBy, Long departmentId, Long warehouseId) {
            this.id = id;
            this.tenantBy = tenantBy;
            this.departmentId = departmentId;
            this.warehouseId = warehouseId;
        }

        @Access(AccessType.PROPERTY)
        @DataColumn(value = WAREHOUSE, fillOnInsert = true)
        public Long getWarehouseId() {
            return warehouseId;
        }

        public void setWarehouseId(Long warehouseId) {
            this.warehouseId = warehouseId;
        }

        @Override
        public String getTenantBy() {
            return tenantBy;
        }

        @Override
        public void setTenantBy(String tenantBy) {
            this.tenantBy = tenantBy;
        }
    }
}
