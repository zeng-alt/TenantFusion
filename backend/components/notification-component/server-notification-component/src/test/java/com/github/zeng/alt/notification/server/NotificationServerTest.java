package com.github.zeng.alt.notification.server;

import com.github.zeng.alt.api.exception.BaseException;
import com.github.zeng.alt.feign.api.ServiceCallMode;
import com.github.zeng.alt.feign.security.ServiceCallAuthentication;
import com.github.zeng.alt.notification.Notification;
import com.github.zeng.alt.notification.NotificationChannel;
import com.github.zeng.alt.notification.NotificationTemplate;
import com.github.zeng.alt.security.api.SecurityUser;
import com.github.zeng.alt.tenant.api.TenantContextHolder;
import io.vavr.control.Option;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 消息生命周期、身份范围和自定义投递渠道。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class NotificationServerTest {
    private final NotificationStore store = mock(NotificationStore.class);
    private final NotificationChannel channel = mock(NotificationChannel.class);
    private final Notification notice = Notification.builder().tenant("master").recipient("alice")
            .category("assigned").subject("审批").referenceId("p1").dedupKey("t1").build();
    private final WebApplicationContextRunner runner = new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(NotificationServerAutoConfiguration.class))
            .withBean(NotificationStore.class, () -> store)
            .withBean(NotificationChannel.class, () -> channel);

    @AfterEach
    void clear() {
        TenantContextHolder.clear();
        SecurityContextHolder.clearContext();
    }

    @Test
    void persistsBeforeCustomChannelAndSuppressesDuplicates() {
        TenantContextHolder.setTenantId("master");
        runner.run(context -> {
            final var controller = context.getBean(NotificationController.class);
            final var service = new ServiceCallAuthentication("workflow", ServiceCallMode.SERVICE,
                    Option.none(), Option.none());
            assertThat(controller.send(service, notice).isSuccess()).isTrue();
            final var order = inOrder(store, channel);
            order.verify(store).save(notice);
            order.verify(channel).deliver(notice);
            when(store.exists(notice)).thenReturn(true);
            controller.send(service, notice);
            verify(channel).deliver(notice);
            verify(store).save(notice);
        });
    }

    @Test
    void deliversTransientMessagesWithoutReadingOrWritingStorage() {
        TenantContextHolder.setTenantId("master");
        runner.run(context -> {
            final var recipient = new InboxRecipient("master", "alice");
            final var subscriber = context.getBean(InboxChanges.class).subscribe(recipient).test();
            final var realtime = notice.toBuilder().persistent(false).content("同步完成").build();
            context.getBean(NotificationTemplate.class).send(realtime);
            subscriber.assertValue(push -> !push.persistent() && "同步完成".equals(push.content()));
            verify(channel).deliver(realtime);
            verifyNoInteractions(store);
            subscriber.cancel();
        });
    }

    @Test
    void emitsOnlyChangesForTheMatchingAccount() {
        final var changes = new InboxChanges();
        final var subscriber = changes.subscribe(new InboxRecipient("master", "alice")).test();
        changes.afterCommit(notice.toBuilder().tenant("other").build());
        changes.afterCommit(notice.toBuilder().recipient("bob").build());
        subscriber.assertNoValues();
        changes.afterCommit(notice);
        subscriber.assertValue(push -> push.persistent() && "审批".equals(push.subject()));
        subscriber.cancel();
    }

    @Test
    void rejectsMissingIdentityAndCrossTenantDelivery() {
        runner.run(context -> {
            final var controller = context.getBean(NotificationController.class);
            assertThatThrownBy(controller::unread).isInstanceOf(BaseException.class);
            final var template = context.getBean(NotificationTemplate.class);
            TenantContextHolder.setTenantId("other");
            assertThatThrownBy(() -> template.send(notice)).isInstanceOf(BaseException.class);
            verifyNoInteractions(store, channel);
        });
    }

    @Test
    void limitsInboxOperationsToTheCurrentAccount() {
        final var alice = new InboxRecipient("master", "alice");
        final var user = SecurityUser.withUsername("alice").tenant("master").id("1").password("unused").roles().build();
        final var token = UsernamePasswordAuthenticationToken.authenticated(user, "", user.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(token);
        TenantContextHolder.setTenantId("master");
        runner.run(context -> {
            final var controller = context.getBean(NotificationController.class);
            assertThatThrownBy(() -> controller.send(token, notice)).isInstanceOf(AccessDeniedException.class);
            when(store.unread(alice)).thenReturn(3L);
            when(store.page(alice, PageRequest.of(1, 5))).thenReturn(Page.empty(PageRequest.of(1, 5)));
            assertThat(controller.unread().getData()).isEqualTo(3);
            assertThat(controller.messages(2, 5).getData().getPageNum()).isEqualTo(2);
            assertThat(controller.read(12).isSuccess()).isTrue();
            verify(store).read(alice, 12);
            TenantContextHolder.setTenantId("other");
            assertThatThrownBy(controller::unread).isInstanceOf(BaseException.class);
        });
    }
}
