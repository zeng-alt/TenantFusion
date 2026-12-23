package com.github.zeng.alt.notification.jpa;

import com.github.zeng.alt.notification.Notification;
import com.github.zeng.alt.notification.NotificationTemplate;
import com.github.zeng.alt.notification.jdbc.JdbcNotificationAutoConfiguration;
import com.github.zeng.alt.notification.server.InboxChanges;
import com.github.zeng.alt.notification.server.InboxRecipient;
import com.github.zeng.alt.notification.server.NotificationServerAutoConfiguration;
import com.github.zeng.alt.notification.server.NotificationStore;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import org.hibernate.cfg.MultiTenancySettings;
import org.hibernate.context.spi.CurrentTenantIdentifierResolver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.data.jpa.autoconfigure.DataJpaRepositoriesAutoConfiguration;
import org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration;
import org.springframework.boot.hibernate.autoconfigure.HibernatePropertiesCustomizer;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.transaction.autoconfigure.TransactionAutoConfiguration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证 JPA 与 JDBC 共用同一张表、行级隔离和提交后推送。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class JpaNotificationTest {
    @AfterEach
    void clear() {
        TenantContextHolder.clear();
    }

    @Test
    void sharesTableWithJdbcAndPublishesOnlyAfterCommit() {
        TenantContextHolder.setTenantId("master");
        runner().run(context -> {
            assertThat(context).hasSingleBean(NotificationStore.class);
            final var source = context.getBean(DataSource.class);
            new ResourceDatabasePopulator(new ClassPathResource("db/notification/message.sql")).execute(source);
            final var jdbc = new JdbcNotificationAutoConfiguration()
                    .jdbcNotificationStore(JdbcClient.create(source));
            final var jpa = context.getBean(NotificationStore.class);
            final var template = context.getBean(NotificationTemplate.class);
            final var tx = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
            final var alice = new InboxRecipient("master", "alice");
            final var notice = Notification.builder().tenant("master").recipient("alice")
                    .category("export").subject("导出完成").referenceId("p1").dedupKey("t1")
                    .content("报表已生成").targetPath("/reports").build();
            final var changes = context.getBean(InboxChanges.class).subscribe(alice).test();
            tx.executeWithoutResult(status -> {
                template.send(notice);
                changes.assertNoValues();
                status.setRollbackOnly();
            });
            assertThat(jpa.unread(alice)).isZero();
            template.send(notice);
            template.send(notice);
            changes.assertValue(push -> push.persistent() && "p1".equals(push.referenceId()));
            assertThat(jdbc.unread(alice)).isOne();
            final var page = PageRequest.of(0, 10);
            final var row = jpa.page(alice, page).getContent().getFirst();
            assertThat(jdbc.page(alice, page).getContent()).containsExactly(row);
            assertThat(row.content()).isEqualTo("报表已生成");
            assertThat(row.targetPath()).isEqualTo("/reports");
            changes.assertValue(push -> row.id().equals(push.id()));
            final long id = Long.parseLong(changes.values().getFirst().id());
            tx.executeWithoutResult(status -> jpa.read(new InboxRecipient("master", "bob"), id));
            assertThat(jpa.unread(alice)).isOne();
            tx.executeWithoutResult(status -> jpa.read(alice, id));
            assertThat(jdbc.unread(alice)).isZero();
            TenantContextHolder.setTenantId("other");
            assertThat(jpa.page(new InboxRecipient("other", "alice"), page)).isEmpty();
            changes.cancel();
        });
    }

    @Test
    void transientDeliveryWaitsForCommitAndNeverCreatesAnUnreadRow() {
        TenantContextHolder.setTenantId("master");
        runner().run(context -> {
            final var source = context.getBean(DataSource.class);
            new ResourceDatabasePopulator(new ClassPathResource("db/notification/message.sql")).execute(source);
            final var tx = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
            final var template = context.getBean(NotificationTemplate.class);
            final var alice = new InboxRecipient("master", "alice");
            final var changes = context.getBean(InboxChanges.class).subscribe(alice).test();
            final var transientNotice = Notification.builder().tenant("master").recipient("alice")
                    .category("export").subject("导出完成").content("报表已生成")
                    .targetPath("/reports").persistent(false).build();
            tx.executeWithoutResult(status -> {
                template.send(transientNotice);
                status.setRollbackOnly();
            });
            tx.executeWithoutResult(status -> {
                template.send(transientNotice);
                changes.assertNoValues();
            });
            changes.assertValue(push -> !push.persistent() && push.id() == null && "/reports".equals(push.targetPath()));
            assertThat(context.getBean(NotificationStore.class).unread(alice)).isZero();
            changes.cancel();
        });
    }

    private ApplicationContextRunner runner() {
        return new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(
                DataSourceAutoConfiguration.class, HibernateJpaAutoConfiguration.class,
                DataJpaRepositoriesAutoConfiguration.class, TransactionAutoConfiguration.class,
                JpaNotificationAutoConfiguration.class, JdbcNotificationAutoConfiguration.class,
                NotificationServerAutoConfiguration.class))
                .withPropertyValues("spring.jpa.hibernate.ddl-auto=none")
                .withBean(HibernatePropertiesCustomizer.class, () -> properties -> properties.put(
                        MultiTenancySettings.MULTI_TENANT_IDENTIFIER_RESOLVER, new TenantResolver()));
    }

    private static final class TenantResolver implements CurrentTenantIdentifierResolver<String> {
        @Override
        public String resolveCurrentTenantIdentifier() {
            return TenantContextHolder.getTenantId();
        }

        @Override
        public boolean validateExistingCurrentSessions() {
            return true;
        }
    }
}
