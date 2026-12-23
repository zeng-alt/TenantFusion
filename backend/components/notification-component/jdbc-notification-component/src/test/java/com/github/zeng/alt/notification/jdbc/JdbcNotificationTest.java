package com.github.zeng.alt.notification.jdbc;

import com.github.zeng.alt.notification.Notification;
import com.github.zeng.alt.notification.NotificationTemplate;
import com.github.zeng.alt.notification.server.InboxRecipient;
import com.github.zeng.alt.notification.server.NotificationServerAutoConfiguration;
import com.github.zeng.alt.notification.server.NotificationStore;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 使用组件自带的建表脚本验证 JDBC 收件箱和本地发送入口。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class JdbcNotificationTest {
    private final InboxRecipient alice = new InboxRecipient("master", "alice");
    private final Notification task = Notification.builder().tenant("master").recipient("alice")
            .category("assigned").subject("待审批").referenceId("p1").dedupKey("t1").build();

    @AfterEach
    void clear() {
        TenantContextHolder.clear();
    }

    @Test
    void returnsDistinctIdsForMessagesWithTheSameBusinessReference() {
        final var source = new EmbeddedDatabaseBuilder().setType(EmbeddedDatabaseType.H2)
                .generateUniqueName(true).build();
        new ResourceDatabasePopulator(new ClassPathResource("db/notification/message.sql")).execute(source);
        final var store = new JdbcNotificationStore(JdbcClient.create(source));
        final var notice = task.toBuilder().dedupKey(null).build();
        final long first = store.save(notice);
        final long second = store.save(notice);
        store.read(alice, first);
        final var rows = store.page(alice, PageRequest.of(0, 2)).getContent();
        assertThat(rows).hasSize(2);
        assertThat(rows).filteredOn(row -> row.readAt() != null).singleElement()
                .satisfies(row -> assertThat(row.id()).isEqualTo(Long.toString(first)));
        assertThat(rows).filteredOn(row -> row.readAt() == null).singleElement()
                .satisfies(row -> assertThat(row.id()).isEqualTo(Long.toString(second)));
    }

    @Test
    void sendsOnceAndOnlyAllowsTheRecipientInTheSameTenantToRead() {
        final DataSource source = new EmbeddedDatabaseBuilder().setType(EmbeddedDatabaseType.H2)
                .generateUniqueName(true).build();
        new ResourceDatabasePopulator(new ClassPathResource("db/notification/message.sql")).execute(source);
        final var manager = new DataSourceTransactionManager(source);
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(JdbcNotificationAutoConfiguration.class,
                        NotificationServerAutoConfiguration.class))
                .withBean(JdbcClient.class, () -> JdbcClient.create(source))
                .withBean(DataSourceTransactionManager.class, () -> manager)
                .run(context -> {
                    final var template = context.getBean(NotificationTemplate.class);
                    final var store = context.getBean(NotificationStore.class);
                    TenantContextHolder.setTenantId("master");
                    template.send(task.toBuilder().persistent(false).build());
                    assertThat(store.unread(alice)).isZero();
                    template.send(task);
                    template.send(task);
                    final var repeat = Notification.builder().tenant("master").recipient("alice")
                            .category("export").subject("报表导出").referenceId("p1")
                            .content("报表已生成").targetPath("/reports").build();
                    template.send(repeat);
                    template.send(repeat);
                    assertThat(store.unread(alice)).isEqualTo(3);
                    final var page = store.page(alice, PageRequest.of(0, 1));
                    assertThat(page.getTotalElements()).isEqualTo(3);
                    assertThat(page.getContent()).singleElement().satisfies(row -> {
                        assertThat(row.subject()).isEqualTo("报表导出");
                        assertThat(row.content()).isEqualTo("报表已生成");
                        assertThat(row.targetPath()).isEqualTo("/reports");
                        assertThat(row.referenceId()).isEqualTo("p1");
                    });
                    final long id = Long.parseLong(page.getContent().getFirst().id());
                    store.read(new InboxRecipient("master", "bob"), id);
                    store.read(new InboxRecipient("other", "alice"), id);
                    assertThat(store.unread(alice)).isEqualTo(3);
                    store.read(alice, id);
                    store.read(alice, id);
                    assertThat(store.unread(alice)).isEqualTo(2);
                    new TransactionTemplate(manager).executeWithoutResult(status -> {
                        template.send(repeat);
                        status.setRollbackOnly();
                    });
                    assertThat(store.unread(alice)).isEqualTo(2);
                    TenantContextHolder.setTenantId("other");
                    assertThatThrownBy(() -> template.send(task)).hasMessageContaining("租户");
                    assertThat(store.page(new InboxRecipient("other", "alice"), PageRequest.of(0, 10))).isEmpty();
                });
    }
}
